package spdcoop.splitscreen;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.HeroSelectScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.RankingsScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.StartScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Game;
import com.watabou.noosa.Scene;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.FileUtils;
import com.watabou.utils.GameSettings;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import spdcoop.api.Elsewhere;
import spdcoop.api.LocalPads;
import spdcoop.base.tutorial.Practice;
import spdcoop.client.Identity;
import spdcoop.client.NetGame;
import spdcoop.client.TogetherScene;
import spdcoop.client.WndMultiplayer;
import spdcoop.net.Messages;
import spdcoop.server.Lobby;

/**
 * Several players on one computer. The game can only show one hero, so every further player gets a window of their own:
 * this same installation once more, without a frame, beside this one. Each joins the same game over the usual connection.
 * This window reads all controllers and tells each other one what its player does with theirs. They end when it does,
 * because they watch the input pipe it holds open.
 */
public final class Splitscreen {
	/** What the other windows are told, each at the start of a line. */
	static final String JOIN = "JOIN ", PAD = "PAD ", PANE = "PANE ", FRONT = "FRONT ", WHO = "WHO ", NEXT = "\u001f";
	/** What they tell. Everything else they print goes to their log. */
	static final String TOLD = "SPLIT ", FOCUS = "FOCUS ", SHAKE = "SHAKE ", SOUND = "SOUND ", HERE = "HERE", ME = "ME ";
	static final String PROPERTY = "spdcoop.split", CHOOSE = "SPDCOOP_SPLIT_CHOOSE", SECRET = "SPDCOOP_SPLIT_SECRET", NAME = "SPDCOOP_SPLIT_NAME", HERO = "SPDCOOP_SPLIT_HERO", HOST = "SPDCOOP_SPLIT_HOST", PASSWORD = "SPDCOOP_SPLIT_PASSWORD";
	private static final String STACKED = "spdcoop_split_stacked", PLAYER = "spdcoop_split_name_", CLASS = "spdcoop_split_hero_";
	/** Seconds that none of the windows is in front before they stop covering the taskbar. One is not for a moment whenever the player goes to another. */
	private static final float AWAY = 0.3f;

	/** Another player's window. */
	private static final class Other {
		final Seats.Seat seat;
		final Process process;
		final int number;
		volatile boolean focused;
		/** Its game has started, and it has a part of the window. */
		volatile boolean here;
		boolean shown;
		/** The player has joined while the game was on. */
		boolean came;
		/** Who they are is settled. */
		boolean chosen;
		String who = "";
		String pad = "";

		Other(int number, Seats.Seat seat, Process process) {
			this.number = number;
			this.seat = seat;
			this.process = process;
		}

		void tell(String line) {
			try {
				OutputStream out = process.getOutputStream();
				out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
				out.flush();
			} catch (IOException e) {
				// it has ended, which the next frame sees
			}
		}
	}

	static final Seats seats = new Seats();
	private static final List<Other> others = new ArrayList<>();
	private static final Ears ears = new Ears();
	/** The room there is for all, or null while this player has a window of their own. */
	private static Panes.Pane screen;
	/** The first player is in the game, so that others can come at once. */
	private static boolean joined;
	/** Where this player's game is, or null while there is none, for those who come later. */
	private static String host, password;
	private static volatile int port;
	/** Everybody's controller is theirs alone, until this player is back at the menus. */
	private static boolean locked;
	/** They have been in a game or its lobby since. */
	private static boolean entered;
	/** Counts the games, so that what was planned for one does not happen in the next. */
	private static int game;
	private static float away;
	/** Frames since this player's window has become a part of the one for all. See {@link SplitWindow#again}. */
	private static int drawn;
	private static boolean front;

	private Splitscreen() {}

	/** This is the window of a second, third or fourth player. */
	public static boolean guest() { return System.getProperty(PROPERTY) != null; }

	/** How many play on this computer. */
	public static int players() { return Math.max(1, seats.all.size()); }

	static boolean stacked() { return GameSettings.getBoolean(STACKED, true); }
	static void stacked(boolean on) { GameSettings.put(STACKED, on); }

	/** Two players have the left and the right half. Otherwise, as from the start, the upper and the lower one. */
	public static boolean vertical() { return !stacked(); }

	public static void vertical(boolean on) {
		stacked(!on);
		Gdx.app.postRunnable(Splitscreen::shareOut);
	}

	/** Whether others have a part of the window now. */
	static boolean several() { return screen != null && others.stream().anyMatch(o -> o.shown); }

	/** The next player to sit down, with the name and hero that this one had the last time. */
	static Seats.Seat sit(int n) {
		Seats.Seat s = new Seats.Seat(seats.free(GameSettings.getString(PLAYER + n, "Player " + n), null), GameSettings.getString(CLASS + n, "WARRIOR"));
		seats.all.add(s);
		return s;
	}

	/** Remembers the names and heroes of everybody but the first, whose are kept elsewhere. */
	static void keep() {
		for (int i = 1; i < seats.all.size(); i++) {
			GameSettings.put(PLAYER + (i + 1), seats.all.get(i).name);
			GameSettings.put(CLASS + (i + 1), seats.all.get(i).hero);
		}
	}

	/** Shares out the window and opens a view for each of the others, if more than one play here. They wait for {@link #join}. */
	public static void begin(String host, int port, String password, String first) {
		if (guest()) return;
		stop();
		Splitscreen.host = host;
		Splitscreen.port = port;
		Splitscreen.password = password;
		lock();
		if (seats.all.size() < 2) return;
		seats.all.get(0).name = first;
		for (Seats.Seat s : seats.all) if (s != seats.all.get(0)) s.name = seats.free(s.name, s);
		int now = game;
		Gdx.app.postRunnable(() -> {
			if (now != game) return;
			for (int i = 1; i < seats.all.size(); i++) {
				try {
					others.add(open(i + 1, seats.all.get(i), false));
				} catch (IOException e) {
					Game.reportException(e);
				}
			}
		});
	}

	/** The run that this player has played alone so far is to be hosted, so that others can join it. */
	private static void alone() {
		game++;
		joined = false;
		host = "127.0.0.1";
		password = "";
	}

	/** Where that is, as soon as it is known. */
	public static void port(int is) { port = is; }

	/** Tells the first player something, whatever is on the screen. */
	public static void say(String what) { Prompt.show(what); }

	/** Why nobody else can join now, or null if somebody can. Empty if there is nothing to say about it. */
	static String full() {
		if (host == null) return TogetherScene.cannot();
		if (!joined) return "";
		return next() == 0 || NetGame.people().size() >= Lobby.MAX_PLAYERS ? "There is no room for another player." : null;
	}

	/** The number of the next player to join, or 0 if all have come. */
	static int next() {
		for (int n = 2; n <= Seats.MOST; n++) {
			int i = n;
			if (others.stream().noneMatch(o -> o.number == i)) return n;
		}
		return 0;
	}

	/** The number of who came last. */
	public static int newest() { return others.isEmpty() ? 2 : others.get(others.size() - 1).number; }

	private static People people;
	private static float look;

	static People people() {
		if (people == null) people = new People(FileUtils.getFileHandle("coop-players.txt").file().toPath().toAbsolutePath());
		return people;
	}

	private static String at() { return NetGame.hosting() ? People.HERE : host + ":" + port; }

	private static long run() {
		long is = NetGame.run();
		return is != 0 || NetGame.hosting() || NetGame.active() || TogetherScene.cannot() == null ? is : people().last(at());
	}

	/** Remembers how far the others here have come, and tells whoever is about to join which characters wait. */
	private static void meet() {
		if (others.isEmpty() || (look -= Game.elapsed) > 0) return;
		look = 0.5f;
		if (NetGame.active()) for (Other o : others) {
			if (o.chosen) for (Messages.Party.Member m : NetGame.people())
				if (m.depth() > 0 && m.name().equalsIgnoreCase(o.seat.name.strip())) people().note(new People.Person(m.name(), m.heroClass(), m.level(), m.depth(), Dungeon.seed, at()));
		}
		if (others.stream().allMatch(o -> o.chosen)) return;
		String who = people().free(run(), playing(null)).stream().map(People.Person::write).collect(Collectors.joining(NEXT));
		for (Other o : others) if (!o.chosen && !who.equals(o.who)) o.tell(WHO + (o.who = who));
	}

	/** The names that are taken in this game, but for that of {@code but}. */
	private static List<String> playing(Seats.Seat but) {
		List<String> out = new ArrayList<>(NetGame.people().stream().map(Messages.Party.Member::name).toList());
		out.add(WndMultiplayer.name());
		for (Other o : others) if (o.chosen && o.seat != but) out.add(o.seat.name);
		return out;
	}

	/** Somebody has picked up this controller, and joins the game that is on. */
	static void add(LocalPads.Pad p) {
		int n = next();
		Seats.Seat s = sit(n);
		// A character that waits in this run is for whoever asks for it, not for whoever comes next.
		long run = host == null ? Dungeon.seed : run();
		for (int i = n; people().in(run, s.name) || !seats.free(s.name, s).equals(s.name) || playing(s).stream().anyMatch(s.name::equalsIgnoreCase); i++) s.name = "Player " + i;
		Seats.give(s, p);
		try {
			boolean solo = host == null;
			if (solo) {
				TogetherScene.begin();
				alone();
			}
			others.add(open(n, s, true));
			if (solo) Prompt.hide(); // that screen says so itself
			else Prompt.show("Player " + n + " is joining...", 30);
		} catch (IOException e) {
			seats.all.remove(s);
			Game.reportException(e);
		}
	}

	/** From here on everybody has the controller they have now. The first player has what they used last, unless it was picked by hand. */
	private static void lock() {
		if (host == null || seats.all.size() < 2) {
			seats.all.clear();
			Seats.Seat first = new Seats.Seat(WndMultiplayer.name(), WndMultiplayer.heroClass().name());
			seats.all.add(first);
			int now = LocalPads.current.get();
			if (ControllerHandler.controllerActive) for (LocalPads.Pad p : LocalPads.all.get()) if (p.id() == now) Seats.give(first, p);
		}
		LocalPads.mine = seats.all.get(0).pad;
		locked = true;
		DropIn.reset();
	}

	/** Back at the menus any controller will do. Whoever was in a game sits down anew for the next. */
	private static void unlock() {
		if (entered) seats.all.clear();
		entered = locked = false;
		LocalPads.mine = LocalPads.ANY;
		DropIn.reset();
	}

	/** Whether a game is on, or the way into one. What comes in between, like the pot or the stairs, belongs to it. */
	private static boolean playing() {
		Scene s = Game.scene();
		if (host != null) return true;
		if (Practice.on()) return false;
		return locked ? !(s instanceof TitleScene || s instanceof StartScene || s instanceof HeroSelectScene || s instanceof RankingsScene) : s instanceof GameScene || s instanceof InterlevelScene;
	}

	/** One window for all, with this player's own in it. */
	private static void widen() {
		screen = SplitWindow.open(room -> {
			screen = room;
			shareOut();
		});
		LocalPads.front = () -> front;
		front = true;
		away = 0;
		drawn = 0;
		SplitWindow.front(true);
	}

	private static Other open(int number, Seats.Seat seat, boolean choose) throws IOException {
		String game = System.getProperty("spdcoop.game");
		if (game == null) throw new IOException("Cannot find the game to open another window of");
		String own = System.getProperty("spdcoop.profile", ""), profile = (own.isEmpty() ? "" : own + "-") + "p" + number;
		settings(number, profile, seat);
		String java = Path.of(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString();
		String classPath = Stream.of(System.getProperty("java.class.path").split(File.pathSeparator))
				.map(p -> Path.of(p).toAbsolutePath().toString()).collect(Collectors.joining(File.pathSeparator));
		ProcessBuilder b = new ProcessBuilder(java, "-Xmx1g", "-D" + PROPERTY + "=" + number, "-Dspdcoop.profile=" + profile,
				"-cp", classPath, "spdcoop.loader.Main", "--game", game);
		b.environment().put(NAME, seat.name);
		b.environment().put(HERO, seat.hero);
		b.environment().put(HOST, host);
		b.environment().put(PASSWORD, password);
		b.environment().put(SECRET, Identity.shared());
		if (choose) b.environment().put(CHOOSE, "1");
		b.redirectErrorStream(true);
		Other o = new Other(number, seat, b.start());
		o.came = choose;
		o.chosen = !choose;
		Thread t = new Thread(() -> read(o, number), "split-output-" + number);
		t.setDaemon(true);
		t.start();
		if (joined) o.tell(JOIN + port);
		return o;
	}

	/** Their window has a folder of its own for settings and progress, which starts out with this player's settings. */
	private static void settings(int number, String profile, Seats.Seat seat) throws IOException {
		Path mine = FileUtils.getFileHandle(GameSettings.DEFAULT_PREFS_FILE).file().toPath().toAbsolutePath();
		Path theirs = mine.getParent().resolveSibling("spd-coop-" + profile).resolve(mine.getFileName());
		Properties p = new Properties();
		boolean fresh = !Files.isRegularFile(theirs);
		if (Files.isRegularFile(fresh ? mine : theirs)) {
			try (InputStream in = Files.newInputStream(fresh ? mine : theirs)) {
				p.loadFromXML(in);
			}
		}
		if (fresh) p.remove("spdcoop_token"); // which would make them the same player
		// Nothing asks or explains at the start, and the first window has the music.
		for (String same : new String[] {"version", "intro", "spdcoop_tutorial_topics"}) {
			String is = switch (same) {
				case "version" -> Integer.toString(Game.versionCode);
				case "intro" -> "false";
				default -> GameSettings.getString(same, "", 4000);
			};
			p.setProperty(same, is);
		}
		p.setProperty("music", "false");
		for (String better : new String[] {"soundtrack", "sfx", "ambience", "music"}) p.setProperty("spdcoop_better_" + better, "false");
		p.setProperty("fullscreen", "false");
		p.setProperty("window_maximized", "false");
		Files.createDirectories(theirs.getParent());
		Path next = theirs.resolveSibling(theirs.getFileName() + ".new");
		try (OutputStream out = Files.newOutputStream(next)) {
			p.storeToXML(out, null);
		}
		Files.move(next, theirs, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	private static void read(Other o, int number) {
		try {
			Files.createDirectories(Path.of("logs"));
			try (BufferedReader in = new BufferedReader(new InputStreamReader(o.process.getInputStream(), StandardCharsets.UTF_8));
					PrintWriter log = new PrintWriter(Files.newBufferedWriter(Path.of("logs", "player-" + number + ".log")), true)) {
				for (String line; (line = in.readLine()) != null; ) {
					if (line.startsWith(TOLD + FOCUS)) o.focused = line.endsWith("1");
					else if (line.startsWith(TOLD + SHAKE)) {
						String[] s = line.substring((TOLD + SHAKE).length()).split(" ");
						float strength = Float.parseFloat(s[0]);
						int ms = Integer.parseInt(s[1]);
						Gdx.app.postRunnable(() -> LocalPads.rumble.shake(o.seat.pad, strength, ms));
					} else if (line.equals(TOLD + HERE)) o.here = true;
					else if (line.startsWith(TOLD + ME)) {
						String[] s = line.substring((TOLD + ME).length()).split(" ", 2);
						Gdx.app.postRunnable(() -> {
							o.chosen = true;
							GameSettings.put(CLASS + number, o.seat.hero = s[0]);
							GameSettings.put(PLAYER + number, o.seat.name = s[1]);
						});
					} else if (line.startsWith(TOLD + SOUND)) {
						String[] s = line.substring((TOLD + SOUND).length()).split(" ", 4);
						float left = Float.parseFloat(s[0]), right = Float.parseFloat(s[1]), pitch = Float.parseFloat(s[2]);
						Gdx.app.postRunnable(() -> play(o, s[3], left, right, pitch));
					} else log.println(line);
				}
			}
		} catch (IOException | NumberFormatException e) {
			// the process ended
		}
	}

	/** This player is in the game's lobby, so the others may come. */
	public static void join() {
		joined = entered = true;
		for (Other o : others) o.tell(JOIN + port);
	}

	/** Which player's sound is being played here. */
	private static int whose = 1;

	/** Whether this window is to play a sound, and it is not one that everybody has heard already. */
	public static boolean hears(Object id) { return others.isEmpty() || ears.fresh(whose, id, System.currentTimeMillis()); }

	private static void play(Other o, String id, float left, float right, float pitch) {
		whose = o.number;
		Elsewhere.sounds = NetGame.active() && NetGame.floorOf(o.seat.name) != Dungeon.depth;
		try {
			Sample.INSTANCE.play(id, left, right, pitch);
		} finally {
			whose = 1;
			Elsewhere.sounds = false;
		}
	}

	/** Called on every frame of the first player's window. */
	public static void frame() {
		boolean play = playing();
		if (play && !locked) lock();
		else if (!play && locked) unlock();
		if (!locked) return;
		if (Game.scene() instanceof GameScene) entered = true;
		boolean changed = false;
		for (Other o : List.copyOf(others)) {
			if (!o.process.isAlive()) {
				// Their controller is free for whoever picks it up next.
				others.remove(o);
				seats.all.remove(o.seat);
				if (o.shown) changed = true;
				else Prompt.hide();
			} else if (o.here && !o.shown) {
				o.shown = changed = true;
				Prompt.hide();
			}
		}
		if (changed) {
			int now = game;
			Gdx.app.postRunnable(() -> {
				if (now != game) return;
				if (screen == null) widen();
				shareOut();
			});
		}
		List<LocalPads.Pad> pads = LocalPads.all.get();
		if (seats.replug(pads)) LocalPads.mine = seats.all.get(0).pad;
		boolean looking = SplitWindow.focused();
		for (Other o : others) looking |= o.focused;
		DropIn.frame(pads, looking);
		meet();
		if (screen == null) return;
		if (drawn < Guest.AGAIN && (++drawn == 3 || drawn == Guest.AGAIN)) Gdx.app.postRunnable(SplitWindow::again);
		Map<Integer, LocalPads.Pad> by = new HashMap<>();
		for (LocalPads.Pad p : pads) by.put(p.id(), p);
		away = looking ? 0 : away + Game.elapsed;
		boolean was = front;
		front = away < AWAY;
		SplitWindow.front(front);
		for (Other o : others) {
			if (front != was) o.tell(FRONT + (front ? 1 : 0));
			String line = PadLine.write(by.get(o.seat.pad));
			if (!line.equals(o.pad)) o.tell(PAD + (o.pad = line));
		}
	}

	/** By their numbers. Whoever is left gets the room of those who have gone. */
	private static void shareOut() {
		if (screen == null) return;
		List<Other> there = others.stream().filter(o -> o.shown).sorted(Comparator.comparingInt(o -> o.number)).toList();
		List<Panes.Pane> panes = Panes.share(screen, there.size() + 1, stacked());
		SplitWindow.place(panes.get(0));
		for (int i = 0; i < there.size(); i++) there.get(i).tell(PANE + SplitWindow.in() + " " + panes.get(i + 1).write());
	}

	/** Closes the other windows, and gives this one its place back. */
	public static void stop() {
		if (guest()) return;
		List<Process> going = others.stream().map(o -> o.process).toList();
		for (Other o : others) {
			try {
				o.process.getOutputStream().close(); // it ends itself when its input does
			} catch (IOException e) {
				// already gone
			}
			o.process.onExit().orTimeout(10, TimeUnit.SECONDS).exceptionally(e -> { o.process.destroy(); return o.process; });
		}
		// Whoever came while the game was on belongs to that game only.
		for (Other o : others) if (o.came) seats.all.remove(o.seat);
		others.clear();
		game++;
		joined = false;
		host = password = null;
		LocalPads.front = null;
		if (screen == null) return;
		screen = null;
		// A window of its own is safe for GLFW only once no other process has a part in it.
		long until = System.currentTimeMillis() + 3000;
		Gdx.app.postRunnable(new Runnable() {
			@Override public void run() {
				if (screen != null) return; // the next game has the same window
				if (going.stream().anyMatch(Process::isAlive) && System.currentTimeMillis() < until) Gdx.app.postRunnable(this);
				else SplitWindow.restore();
			}
		});
	}
}
