package spdcoop.server;

import spdcoop.api.AttackMode;
import spdcoop.realtime.Pace;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.scenes.AlchemyScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.AmuletScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.SurfaceScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.Signal;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import spdcoop.api.Difficulty;
import spdcoop.api.Thrown;
import spdcoop.net.Codec;
import spdcoop.net.Message;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.net.ProtocolException;
import spdcoop.net.WsFrame;
import spdcoop.realtime.HeroInput;
import spdcoop.realtime.NextInput;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.Settings;
import spdcoop.server.headless.Stage;
import spdcoop.server.ws.WsConnection;
import spdcoop.server.ws.WsServer;

/**
 * The host: takes connections, turns what players send into play, and tells everyone what
 * happened. All of it runs on the one thread that calls {@link #beat}; the socket threads only
 * fill queues. See {@code docs/06-multiplayer.md}.
 *
 * <p>Nothing a client sends is trusted. A message that makes no sense is ignored, one that cannot
 * be read ends the connection, and rules only ever run on the player's own hero.
 */
public final class GameServer implements AutoCloseable {
	/** How long a new connection may stay silent before it is dropped. */
	static final long HELLO_MS = 10_000;
	/** How long a player may stay silent; clients ping every couple of seconds. */
	static final long SILENT_MS = 15_000;
	/** Connections that may wait to say hello at one time. */
	static final int MAX_WAITING = 16;
	/** More messages than this in one beat end the connection. A network that stuttered can bring many at once. */
	static final int MAX_PER_BEAT = 500;
	/** What one player may send over a longer time. A window sends far less; the rest is dropped. */
	private static final int ORDERS_AT_ONCE = 200, ORDERS_A_SECOND = 60;
	private static final int LINES_AT_ONCE = 5;
	private static final float LINES_A_SECOND = 0.5f;
	/** Wrong passwords from one address before it has to wait. */
	private static final int GUESSES = 5;
	private static final long GUESS_MS = 60_000;
	/** Beats between looks at what each player carries: about seven looks a second. */
	static final int NEWS_BEATS = 6;

	/** After this long without a word from a connection, someone of the same name may take over. */
	static final long GONE_MS = 5_000;
	static final String KICKED = "You were removed from the game";
	private static final String NOT_SAVED = "The host cannot save this run.";
	private static final String NOT_YET = "That does not work in multiplayer yet.";

	private record Waiting(WsConnection conn, long since) {}

	/** How long a fallen hero lies there before they get up at the stairs. */
	static final long RESPAWN_MS = 10_000;
	/** How long after the last hero fell the next run starts. */
	static final long OVER_MS = 10_000;
	/** How long everyone looks at the end of a run that was won before the next one starts. */
	static final long WON_MS = 30_000;
	static final long SAVE_MS = 60_000;
	/** How long a boss of a public dungeon stays dead, at least. */
	static final long BOSS_MS = 30_000;
	/** Least time between two looks at how everyone is. */
	private static final long PARTY_MS = 200;
	/** Heroes kept for players who left. The one who left first is forgotten first. */
	static final int MAX_AWAY = 50;

	private long partyAt;
	/** What everyone was last told about the party. */
	private List<Messages.Party.Member> party = List.of();

	private static final class Player {
		final Session session;
		final Seat seat;
		Hero hero;
		/** The hero has no health left and is out of the floor's play. */
		boolean down;
		/** Away from the keyboard; the hero knows it too. */
		boolean afk;
		/** The hero has an ankh, and is being asked what to keep. */
		boolean dying;
		/** Whether the fallen hero may get up by themselves once nobody on the floor can help. */
		boolean alone;
		/** When they do, or 0 while that is not under way. */
		long riseAt;
		/** When they start over with a new hero, which happens only in a public dungeon, or 0. */
		long anewAt;
		/** The fallen friend this player is on the way to, to help them up, or null. */
		Player helps;
		/** What the player last asked for, or null. Carried out once the hero is free. */
		Message wish;
		/** An item to use, a friend to strike, or something else besides walking. It waits for the hero, and walking waits for it. */
		Message order;
		long heard;
		/** What the player was last told they carry and are. */
		String bag = "", self = "";
		/** Whether the last news could not be made. Said once, not on every beat. */
		boolean stale;
		/** Whether the window may still show the floor the hero just left, so that a click in it means nothing. */
		boolean away;
		/** A window covers the dungeon there. */
		boolean paused;
		private final Allowance orders, lines;

		Player(Session session, Seat seat, long now) {
			this.session = session;
			this.seat = seat;
			hero = seat.hero;
			heard = now;
			orders = new Allowance(ORDERS_AT_ONCE, ORDERS_A_SECOND, now);
			lines = new Allowance(LINES_AT_ONCE, LINES_A_SECOND, now);
		}
	}

	/** Somebody who has been let in and is not in the dungeon yet. Their name is taken. */
	private static final class Guest {
		final Session session;
		final HeroClass cls;
		final String token;
		/** The fingerprint of that. */
		final String owner;
		/** Whether the game may start as far as they are concerned. */
		boolean ready;
		long heard;
		final Allowance orders, lines;

		Guest(Session session, HeroClass cls, String token, long now) {
			this.session = session;
			this.cls = cls;
			this.token = token;
			owner = Seat.print(token);
			heard = now;
			orders = new Allowance(ORDERS_AT_ONCE, ORDERS_A_SECOND, now);
			lines = new Allowance(LINES_AT_ONCE, LINES_A_SECOND, now);
		}
	}

	private final List<Guest> guests = new ArrayList<>();
	private final String password;
	/** What this game is called in the list of games, or "" when it is private. */
	private String title = "";
	private int most = Lobby.MAX_PLAYERS;
	/** The commands, or null. */
	private Console console;
	/** The fingerprint of the player whose game this is, or "" when nobody in it hosts it. */
	private String host = "";
	/** A difficulty that has yet to be set, or null. */
	private volatile Difficulty picked;
	private final ConcurrentLinkedQueue<String> commands = new ConcurrentLinkedQueue<>();
	/** The other games that run beside this one, for whoever asks what there is. */
	private Listing listing = new Listing();
	private final WsServer socket;
	private final Server server = new Server();
	/** Something to show or play, the floor it happened on and the hero whose turn it was about. */
	private record Shown(Messages.GameEvent event, Level floor, Hero about) {}
	/** What happened since the last report. Orders and answers cause some of it before a floor's own step. */
	private final List<Shown> events = new ArrayList<>();
	private final Lobby lobby;
	private final ConcurrentLinkedQueue<WsConnection> arrivals = new ConcurrentLinkedQueue<>();
	private final List<Waiting> waiting = new ArrayList<>();

	private record Guesses(int wrong, long since) {}
	/** Who has lately tried wrong passwords, by address. */
	private final Map<String, Guesses> guesses = new HashMap<>();
	private final Map<Session, Player> players = new HashMap<>();
	private final Map<Room, Broadcaster> broadcasters = new HashMap<>();
	private final Questions questions = new Questions(this::tell);
	/** The rules' own lines go to the player whose hero they are about. */
	private final Signal.Listener<String> log = line -> {
		if (Dungeon.hero != null && !line.equals(GLog.NEW_LINE)) tell(Dungeon.hero, new Messages.Event(new Messages.Text(line)));
		return false;
	};
	/** Heroes the rules sent to another floor since the last look. */
	private final Map<Hero, Trip> trips = new LinkedHashMap<>();
	/** The heroes of players who left, by name. */
	private final Map<String, Seat> away = new LinkedHashMap<>();
	/** Heroes whose ankh window has been answered. */
	private final List<Hero> risen = new ArrayList<>();
	/** Where the run is saved, or null when it is not. */
	private final Path file;
	/** The run is somebody's own that others have joined, or null. */
	private final SoloRun solo;
	private long time, savedAt;
	/** When the next run starts because everyone has fallen, or 0. */
	private long overAt;
	/** Somebody has taken the Amulet's ending. The dungeon stands still until {@link #overAt}. */
	private boolean won;
	private boolean saveDue, saveFailed;
	/** Since when the boss of a floor of a public dungeon has been dead. */
	private final Map<Room, Long> slain = new HashMap<>();
	private int beats, failures;
	private LongConsumer after = now -> { };
	private volatile boolean stopped;

	/** What the player of the hero with this number is called, or null when they are not in the dungeon now. */
	private String nameOf(int hero) {
		for (Player p : players.values()) if (p.hero != null && p.hero.id() == hero) return p.seat.name;
		return null;
	}

	/** Listens on {@code address}, or on every network interface when it is null. */
	public GameServer(int port, InetAddress address, String password, long seed) throws IOException {
		this(port, address, password, seed, null, false);
	}

	/** The run is saved in {@code file}, and goes on from there if {@code resume} is set and there is one. */
	public GameServer(int port, InetAddress address, String password, long seed, Path file, boolean resume) throws IOException {
		this(port, address, password, seed, file, resume, null);
	}

	/** Goes on with {@code solo} instead, unless that is null, and keeps it up to date. */
	public GameServer(int port, InetAddress address, String password, long seed, Path file, boolean resume, SoloRun solo) throws IOException {
		this.file = file;
		this.solo = solo;
		Thrown.Party.names(this::nameOf);
		this.password = password == null ? "" : password;
		if (GamesInProgress.selectedClass == null) GamesInProgress.selectedClass = HeroClass.WARRIOR;
		server.start(seed);
		Stands.Sink sink = new Stands.Sink() {
			@Override public void record(String what) {}
			@Override public void swing(Char who, int cell) {
				int w = Dungeon.level.width();
				show(new Messages.Swing(who.id(), cell % w, cell / w));
			}
			@Override public void bolt(int type, Char who, int cell) {
				int w = Dungeon.level.width();
				show(new Messages.Bolt(type, who.pos % w, who.pos / w, cell % w, cell / w));
			}
			@Override public void thrown(int image, int from, int to) {
				int w = Dungeon.level.width();
				show(new Messages.Bolt(-1 - image, from % w, from / w, to % w, to / w));
			}
			@Override public void status(Char who, int color, String text, int icon) {
				show(new Messages.Status(who.id(), color, text, icon));
			}
			@Override public void pose(Char who, String name, int[] args) {
				List<Integer> boxed = new ArrayList<>();
				for (int a : args) boxed.add(a);
				show(new Messages.Pose(who.id(), name, boxed));
			}
			@Override public void sound(String name, float volume, float pitch) {
				show(new Messages.Sound(name, (int) (volume * 100), (int) (pitch * 100)));
			}
			@Override public void checked(int cell, int source) {
				int who = Dungeon.hero == null ? 0 : Dungeon.hero.id();
				// One message for all the cells of a search.
				if (!events.isEmpty()) {
					Shown last = events.get(events.size() - 1);
					if (last.floor() == Dungeon.level && last.event() instanceof Messages.Pose p && p.name().equals(Messages.Pose.CHECKED)
							&& p.actorId() == who && p.args().get(0) == source) {
						p.args().add(cell);
						return;
					}
				}
				show(new Messages.Pose(who, Messages.Pose.CHECKED, new ArrayList<>(List.of(source, cell))));
			}
			@Override public void warning(int cell, float delay) {
				int w = Dungeon.level.width();
				show(new Messages.Warning(cell % w, cell / w, (int) (delay * RealTime.turnSeconds() * 1000)));
			}
		};
		lobby = new Lobby(server, sink);
		if (solo != null || resume && file != null && Files.exists(file)) {
			List<Room> rooms = new ArrayList<>();
			List<Seat> seats = new ArrayList<>();
			if (solo != null) solo.read(file, sink, rooms, seats);
			else RunSave.read(file, sink, rooms, seats);
			lobby.resume(rooms);
			for (Seat s : seats) away.put(Seat.key(s.name), s);
		}
		socket = new WsServer(port, address);
		socket.start(arrivals::add);
		GLog.update.add(log);
		allInside = (h, inside) -> {
			Player p = player(h);
			if (p == null) return true;
			Lobby.Slot slot = lobby.slotOf(p.session);
			if (slot == null) return true;
			for (Hero other : slot.heroes()) {
				if (other == h) continue;
				Player o = player(other);
				if (o == null || !other.isAlive() || o.down || o.afk) continue;
				if (!inside.test(other.pos)) return false;
			}
			return true;
		};
		Stage.asker = questions;
		Stage.door = this::leaving;
		Stage.mourner = mourner;
		Stage.allInside = allInside;
		Stage.rewards = new QuestRewards(lobby);
		Stage.playing = lobby::playing;
	}

	/**
	 * Puts this game in the list that anybody at this address can ask for; an empty name keeps it private.
	 * {@code beside} are the ports of the other games on this computer that the list may name.
	 */
	public void list(String name, int... beside) {
		title = name.strip();
		listing.close();
		listing = new Listing(beside);
	}

	/** Players this game takes, up to {@link Lobby#MAX_PLAYERS}. */
	public void limit(int players) { most = Math.max(1, Math.min(Lobby.MAX_PLAYERS, players)); }

	/** Gives whoever runs this server something to type in; {@code out} gets the answers and the news. */
	public void console(Path bans, Path ops, Consumer<String> out) { console = new Console(this, bans, ops, out); }

	/** A player hosts this game, and may use the commands in it. {@code owner} is their {@link #fingerprint}. */
	public void host(String owner) {
		host = owner;
		console = new Console(this, null, null, line -> { });
	}

	/** How a player's secret is known again without keeping it. */
	public static String fingerprint(String token) { return Seat.print(token); }

	/** Whether the player with this fingerprint may use the commands. */
	private boolean op(String owner) { return !owner.isEmpty() && (owner.equals(host) || console != null && console.op(owner)); }

	/** One line that was typed there. Safe from any thread. */
	public void command(String line) { commands.add(line); }

	/** The host picked another difficulty. Everyone is told, and it counts from now on. Safe from any thread. */
	public void difficulty(Difficulty d) { picked = d; }

	private void tell(String news) { if (console != null) console.tell(news); }

	public int port() { return socket.port(); }
	public Lobby lobby() { return lobby; }

	/** Runs until {@link #stop}, 40 beats a second. Falls behind rather than racing to catch up. */
	public void run() {
		long step = (long) (RealTime.DT * 1e9);
		long next = System.nanoTime();
		while (!stopped) {
			long now = System.currentTimeMillis();
			beat(now);
			after.accept(now);
			next += step;
			long wait = next - System.nanoTime();
			if (wait < -5 * step) next = System.nanoTime();
			if (wait > 0) {
				try {
					Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
				} catch (InterruptedException e) {
					stopped = true;
				}
			}
		}
		close();
	}

	/** Has this called with the time after every beat, on the same thread. */
	public void after(LongConsumer what) { after = what; }

	/** Asks {@link #run} to end. Safe from any thread. */
	public void stop() { stopped = true; }

	@Override public void close() {
		save();
		listing.close();
		socket.close();
		GLog.update.remove(log);
		if (Stage.asker == questions) {
			Stage.asker = null;
			Stage.door = null;
			Stage.mourner = null;
			Stage.allInside = null;
			Stage.rewards = null;
			Stage.playing = null;
		}
	}

	/** One step of everything: listen, act, advance, report, then let newcomers in. */
	public void beat(long now) {
		beats++;
		time = now;
		questions.time(now);
		dropLost(now);
		for (Player p : new ArrayList<>(players.values())) listen(p, now);
		for (Lobby.Slot slot : lobby.slots()) {
			if (won) break; // on whichever floor it happened
			if (slot.size() == 0) continue; // a floor without players waits for the next one
			Room room = slot.room();
			try {
				for (Session s : slot.players()) {
					Player p = players.get(s);
					room.withHero(p.hero, () -> attempt(p, () -> {
						if (questions.late(p.hero)) {
							if (p.dying) fall(p); // no answer about the ankh: like anyone without one
							else questions.cancel(p.hero);
						}
						act(p);
					}));
				}
				if (!paused()) room.step();
				report(slot);
			} catch (RuntimeException e) {
				// A rule broke on this floor. Its players hear about it; other floors play on.
				Game.reportException(e);
				e.printStackTrace();
				for (Session s : slot.players()) leave(s, WsFrame.CLOSE_GOING_AWAY, "The game on this floor broke");
				lobby.close(slot);
			}
		}
		events.clear();
		if (!won) {
			travel(now);
			rise(now);
			if (Rules.now().open()) bosses(now);
		}
		party(false);
		broadcasters.keySet().retainAll(lobby.rooms());
		greet(now);
		lobby(now);
		over(now);
		Difficulty d = picked;
		if (d != null) {
			picked = null;
			if (d != Settings.difficulty()) {
				Settings.difficulty(d);
				announce("The difficulty is now " + (d == Difficulty.EASY ? "Easy." : "Normal."));
			}
		}
		if (console != null) for (String line; (line = commands.poll()) != null; ) console.run(line);
		if (saveDue || now - savedAt >= SAVE_MS && !players.isEmpty()) save();
	}

	// ---- joining and leaving ----

	private void greet(long now) {
		for (WsConnection c; (c = arrivals.poll()) != null; ) {
			if (waiting.size() >= MAX_WAITING) c.close(WsFrame.CLOSE_POLICY, "busy");
			else waiting.add(new Waiting(c, now));
		}
		for (Waiting w : new ArrayList<>(waiting)) {
			byte[] first = w.conn.poll(); // what follows belongs to the lobby
			if (first == null) {
				if (!w.conn.closed() && now - w.since < HELLO_MS) continue;
				w.conn.close(WsFrame.CLOSE_POLICY, "no hello");
			} else {
				hello(w.conn, first, now);
			}
			waiting.remove(w);
		}
	}

	private void hello(WsConnection conn, byte[] frame, long now) {
		Messages.Hello hello;
		try {
			Message first = Codec.decode(frame);
			if (first instanceof Messages.Look x) {
				List<Messages.Games.Game> own = title.isEmpty() ? List.of()
						: List.of(new Messages.Games.Game(title, port(), count(), most, !password.isEmpty()));
				listing.answer(conn, own, x.all());
				return;
			}
			if (!(first instanceof Messages.Hello h)) throw new ProtocolException("expected hello");
			hello = h;
		} catch (ProtocolException e) {
			conn.close(WsFrame.CLOSE_PROTOCOL, "expected hello");
			return;
		}
		String name = hello.name().strip();
		HeroClass cls = heroClass(hello.heroClass());
		String no = null;
		if (hello.proto() != Protocol.VERSION) no = "This server uses a different version of the mod";
		else if (!hello.gameVer().equals(Game.version)) no = "This server runs game version " + Game.version;
		else if (console != null && console.banned(conn.address(), Seat.print(hello.token()))) no = "You are banned from this server";
		else if (guessing(conn, now)) no = "Too many wrong passwords. Try again in a minute";
		else if (!same(hello.password(), password)) no = wrong(conn, now);
		else if (name.isEmpty() || name.length() > Protocol.NAME_MAX || name.chars().anyMatch(Character::isISOControl))
			no = "Choose a name of 1 to " + Protocol.NAME_MAX + " characters";
		else if (cls == null) no = "Unknown hero class";
		else if (hello.token().length() > Protocol.TOKEN_MAX) no = "This server uses a different version of the mod";
		else {
			Guest here = guest(name);
			if (here != null && now - here.heard > GONE_MS && Seat.print(here.token).equals(Seat.print(hello.token()))) dismiss(here, "You joined again");
			else if (here != null) no = "Someone called " + here.session.name() + " is already here. Choose another name";
			Player same = playing(name);
			Seat kept = same != null ? same.seat : away.get(Seat.key(name));
			// Their old connection may take a while to be missed.
			if (same != null && now - same.heard > GONE_MS && kept.belongsTo(hello.token())) leave(same.session, WsFrame.CLOSE_NORMAL, "You joined again");
			else if (same != null) no = "Someone called " + same.session.name() + " is already playing. Choose another name";
			else if (kept != null && !kept.belongsTo(hello.token())) no = "The hero " + kept.name + " belongs to another player. Choose another name";
			if (no == null && count() >= most) no = "This game is full";
		}
		if (no != null) {
			try {
				conn.send(Codec.encode(new Messages.Refuse(no)));
			} catch (IOException e) {
				// already gone
			}
			conn.close(WsFrame.CLOSE_NORMAL, "refused");
			return;
		}
		guests.add(new Guest(new Session(lobby.nextId(), name, conn), cls, hello.token(), now));
		tell(name + " is in the lobby, from " + conn.address() + ".");
		party();
	}

	/** Whether the lobby waits for its first player to start the game, as nobody is in the dungeon. */
	private boolean gathering() { return players.isEmpty(); }

	/**
	 * Everyone in the lobby: they may chat, and go down when they like if somebody is there already.
	 * Otherwise they say when they are ready, and go down together.
	 */
	private void lobby(long now) {
		for (Guest g : new ArrayList<>(guests)) {
			if (!guests.contains(g)) continue; // gone down with the others just now
			boolean enter = false;
			List<Message> in = g.session.take();
			if (!in.isEmpty()) g.heard = now;
			for (Message m : in.size() > MAX_PER_BEAT ? List.<Message>of() : in) {
				if (!g.orders.take(now)) continue;
				if (m instanceof Messages.Ping x) send(g.session, new Messages.Pong(now, x.clientTime()));
				else if (m instanceof Messages.Chat x) chat(g.session, g.owner, g.lines, x.text());
				else if (m instanceof Messages.Order x && x.what() == Messages.Order.ENTER) {
					enter = true;
					break; // they send nothing else until they are there
				} else if (m instanceof Messages.Order x && (x.what() == Messages.Order.READY || x.what() == Messages.Order.NOT_READY)) {
					g.ready = x.what() == Messages.Order.READY;
					party();
				} else if (m instanceof Messages.Order x && x.what() == Messages.Order.KICK && console != null && op(g.owner)) {
					console.run("kick " + x.name(), g.session.name(), answer(g.session));
				}
			}
			if (g.session.lost() || in.size() > MAX_PER_BEAT || now - g.heard > SILENT_MS) dismiss(g, "Timed out");
			else if (enter && gathering()) start(g, now);
			else if (enter) enter(g, now);
		}
	}

	/** Sends everyone in the lobby down, if {@code by} is the first of them and the others are ready. */
	private void start(Guest by, long now) {
		if (guests.get(0) != by || guests.stream().anyMatch(g -> g != by && !g.ready)) {
			party(); // somebody came or changed their mind meanwhile
			return;
		}
		List<Guest> all = new ArrayList<>(guests);
		// Those who go on with a hero first, so that a new hero comes to where they are.
		all.sort(Comparator.comparing(g -> !away.containsKey(Seat.key(g.session.name()))));
		lobby.together(all.size(), () -> { for (Guest g : all) enter(g, now); });
	}

	private void dismiss(Guest g, String why) {
		if (!guests.remove(g)) return;
		g.session.close(WsFrame.CLOSE_POLICY, why);
		tell(g.session.name() + " has left the lobby.");
		party();
	}

	/** Puts somebody from the lobby on a floor, with the hero they left behind if there is one. */
	private void enter(Guest g, long now) {
		guests.remove(g);
		Session s = g.session;
		String name = s.name();
		Seat seat = away.remove(Seat.key(name));
		boolean back = seat != null;
		Lobby.Slot slot;
		if (back) {
			slot = lobby.enter(s, seat.hero, new Trip(seat.depth, seat.branch, null, seat.hero.pos, false, false, true));
		} else {
			slot = lobby.join(s, g.cls);
			seat = new Seat(name, g.cls, slot.heroOf(s));
		}
		if (seat.owner.isEmpty()) seat.owner = Seat.print(g.token);
		Player p = new Player(s, seat, now);
		players.put(s, p);
		if (solo != null) solo.begin();
		tell(name + " is in the dungeon" + (back ? " again." : "."));
		if (saveFailed) say(p, GLog.WARNING + NOT_SAVED);
		send(s, new Messages.Welcome(s.id(), Protocol.VERSION, p.hero.id()));
		show(s, slot, now);
		if (!Rules.now().words().isEmpty()) say(p, GLog.HIGHLIGHT + "In this game: " + String.join("; ", Rules.now().words()) + ".");
		if (back) say(p, GLog.POSITIVE + "Welcome back, " + seat.name + ".");
		// They left while they lay there, so they fall again, ankh and all.
		if (!p.hero.isAlive()) slot.room().withHero(p.hero, () -> attempt(p, () -> p.hero.die(null)));
		party();
	}

	/** Whether this address has to wait before it may try another password. */
	private boolean guessing(WsConnection conn, long now) {
		guesses.values().removeIf(g -> now - g.since > GUESS_MS);
		Guesses g = guesses.get(conn.address());
		return g != null && g.wrong >= GUESSES;
	}

	private String wrong(WsConnection conn, long now) {
		guesses.merge(conn.address(), new Guesses(1, now), (a, b) -> new Guesses(a.wrong + 1, a.since));
		return "Wrong password";
	}

	/** Everyone who takes up a place, in the dungeon or in the lobby. */
	public int count() { return lobby.playerCount() + guests.size(); }

	private Guest guest(String name) {
		for (Guest g : guests) if (Seat.key(g.session.name()).equals(Seat.key(name))) return g;
		return null;
	}

	private Player playing(String name) {
		for (Player p : players.values()) if (Seat.key(p.seat.name).equals(Seat.key(name))) return p;
		return null;
	}

	/** Shows a player the floor they have just come to, and shows them to the others on it. */
	private void show(Session s, Lobby.Slot slot, long now) {
		Hero hero = slot.heroOf(s);
		Room room = slot.room();
		Broadcaster b = broadcasters.computeIfAbsent(room, r -> new Broadcaster());
		room.withHero(hero, () -> {
			// Bring the others up to date first, so that this player starts level with them.
			List<Messages.Delta.Change> news = b.changes(room);
			for (Session other : slot.players()) if (other != s && !news.isEmpty()) send(other, new Messages.Delta(news));
			send(s, new Messages.Snapshot(room.depth(), now, Saves.floor(room.level()), Saves.actor(hero)));
			// The floor as it is now, over and above whatever the snapshot's save carried.
			send(s, new Messages.Floor(room.news().full(room.level())));
			List<Messages.Delta.Change> others = Broadcaster.others(room, hero);
			if (!others.isEmpty()) send(s, new Messages.Delta(others));
		});
	}

	// ---- from floor to floor ----

	/** The rules want to show the current hero another screen. The one between two floors is a trip. */
	private void leaving(Class<?> scene) {
		Hero h = Dungeon.hero;
		if (scene == InterlevelScene.class && InterlevelScene.mode == InterlevelScene.Mode.RESURRECT) {
			risen.add(h);
			return;
		}
		Trip t = scene == InterlevelScene.class ? Trip.asked() : null;
		if (t != null) {
			trips.put(h, t);
			return;
		}
		if (scene == AlchemyScene.class) Kettle.open();
		else if (scene == AmuletScene.class) amulet(h);
		else if (scene == SurfaceScene.class) win(h, true);
		else tell(h, new Messages.Event(new Messages.Text(GLog.WARNING + NOT_YET)));
		// The rules think the hero is on that screen by now. They are not, and can do something else.
		h.curAction = null;
		if (!h.ready) h.next();
	}

	/** What the original's Amulet screen says and offers. */
	private void amulet(Hero h) {
		String words = AmuletScene.noText ? "" : com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(AmuletScene.class, "text") + "\n\n";
		GameScene.show(new WndOptions(com.shatteredpixel.shatteredpixeldungeon.messages.Messages.titleCase(com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(Amulet.class, "name")),
				words + "Ending the game here ends it for everyone.",
				com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(AmuletScene.class, "exit"),
				com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(AmuletScene.class, "stay")) {
			@Override protected void onSelect(int i) { if (i == 0 && h.isAlive() && h.belongings.getItem(Amulet.class) != null) win(h, false); }
		});
	}

	/** One hero with the Amulet wins the run for everyone. */
	private void win(Hero h, boolean surface) {
		Player by = player(h);
		if (won || by == null) return;
		won = true;
		overAt = time + WON_MS;
		forgetSave();
		Dungeon.updateLevelExplored(); // the other floors were counted when somebody left them
		Statistics.gameWon = true;
		Bundle stats = new Bundle();
		Statistics.storeInBundle(stats);
		byte[] bytes = Saves.bytes(stats);
		for (Player p : players.values()) {
			questions.close(p.hero);
			send(p.session, new Messages.Ended(by.seat.name, surface, WON_MS, bytes));
		}
	}

	/** Moves everyone who took a way off their floor. Floors are between steps now, so they can be swapped. */
	private void travel(long now) {
		if (trips.isEmpty()) return;
		Map<Hero, Trip> all = new LinkedHashMap<>(trips);
		trips.clear();
		boolean moved = false;
		for (Player p : new ArrayList<>(players.values())) {
			Trip t = all.get(p.hero);
			if (t == null || !p.hero.isAlive()) continue;
			moved = true;
			if (p.afk) back(p);
			questions.forget(p.hero);
			startOver(p);
			try {
				show(p.session, lobby.travel(p.session, t), now);
			} catch (RuntimeException e) {
				failures++;
				Game.reportException(e);
				e.printStackTrace();
				leave(p.session, WsFrame.CLOSE_GOING_AWAY, "The way to the next floor broke");
			}
		}
		if (moved) {
			party();
			saveSoon();
		}
	}

	/** The window starts over with a new floor, and has to be told everything again. */
	private static void startOver(Player p) {
		p.wish = p.order = null;
		p.away = true;
		p.bag = p.self = "";
	}

	// ---- falling and getting up ----

	private Player player(Hero h) {
		for (Player p : players.values()) if (p.hero == h) return p;
		return null;
	}

	/** What the rules say when a hero has no health left. Runs in the middle of a step. */
	private final Stage.Mourner mourner = new Stage.Mourner() {
		@Override public void fallen(Hero h, Object cause) {
			Player p = player(h);
			if (p == null) return;
			if (cause instanceof Hero.Doom d) d.onDeath(); // says what it was
			fall(p);
		}

		@Override public void dying(Hero h) {
			Player p = player(h);
			if (p == null) return;
			p.down = p.dying = true;
			p.wish = p.order = null;
			Reviving.fall(h);
		}

		@Override public boolean down(Hero h) {
			Player p = player(h);
			return p != null && p.down;
		}
	};

	/** The Tengu's door holds while a friend is still outside: true when every other living hero
	 *  of the floor is past the door's row. A hero nobody knows, one already down, or one not on
	 *  this floor never holds it, so a fight can never be stalled by someone who cannot join.
	 *  Set in the constructor, once the lobby exists. */
	private final java.util.function.BiPredicate<Hero, java.util.function.IntPredicate> allInside;

	/** The hero lies there now. Call it on their floor. */
	private void fall(Player p) {
		boolean boss = Dungeon.bossLevel() || Dungeon.level.locked;
		questions.close(p.hero);
		p.down = true;
		p.dying = false;
		p.wish = p.order = null;
		p.helps = null;
		p.riseAt = p.anewAt = 0;
		p.alone = !boss && p.seat.respawns < Seat.RESPAWNS;
		send(p.session, new Messages.Respawn(0));
		say(p, GLog.NEGATIVE + "You have fallen. A friend can help you up." + (p.alone ? "" : boss ? " Nobody gets up alone on a boss floor." : " You have no returns left."));
		for (Player x : players.values()) if (x != p) say(x, GLog.WARNING + p.seat.name + " has fallen. Clear the room, then step onto them to help them up.");
		party();
	}

	/** Gets everyone up whose time has come. Floors are between steps now. */
	private void rise(long now) {
		for (Player p : new ArrayList<>(players.values())) {
			if (!p.down) {
				help(p, now);
				continue;
			}
			Lobby.Slot slot = lobby.slotOf(p.session);
			if (!p.dying) slot.room().rest(p.hero);
			if (risen.remove(p.hero)) raise(p, slot, Room.Rise.ANKH, now);
			else if (p.riseAt > 0 && now >= p.riseAt) raise(p, slot, Room.Rise.STAIRS, now);
			else if (p.alone && !p.dying && p.riseAt == 0 && !Reviving.friendStanding(slot.heroes(), p.hero)) {
				p.riseAt = now + RESPAWN_MS;
				send(p.session, new Messages.Respawn(RESPAWN_MS));
				say(p, GLog.WARNING + "Nobody on this floor can help you, so you will be back at the stairs soon. Returns left: " + (Seat.RESPAWNS - p.seat.respawns) + ".");
			} else if (p.anewAt > 0 && now >= p.anewAt) anew(p, now);
			else if (Rules.now().open() && !p.alone && !p.dying && p.anewAt == 0 && !Reviving.friendStanding(slot.heroes(), p.hero)) {
				p.anewAt = now + OVER_MS;
				send(p.session, new Messages.Respawn(OVER_MS));
				say(p, GLog.NEGATIVE + "Nobody on this floor can help you, and this hero is lost. A new one starts on the first floor in " + OVER_MS / 1000 + " seconds.");
			}
		}
		risen.clear();
	}

	/** Whoever lies on this cell of the current floor and can be helped up, or null. */
	private Player fallenAt(int cell) {
		for (Player p : players.values()) {
			if (p.down && !p.dying && p.hero.pos == cell && lobby.slotOf(p.session).room().level() == Dungeon.level) return p;
		}
		return null;
	}

	/** Helps up the friend this player went to, once they stand on them. */
	private void help(Player p, long now) {
		Player friend = p.helps;
		if (friend == null || !p.hero.ready || p.hero.curAction != null || p.wish != null || p.order != null) return;
		p.helps = null; // there, or stopped on the way
		Lobby.Slot slot = lobby.slotOf(p.session);
		if (!friend.down || friend.dying || lobby.slotOf(friend.session) != slot || friend.hero.pos != p.hero.pos) return;
		String why = slot.room().blocked(p.hero.pos);
		if (why != null) {
			say(p, GLog.WARNING + why);
			return;
		}
		slot.room().withHero(p.hero, () -> p.hero.spendAndNext(Reviving.TURNS));
		say(p, GLog.POSITIVE + friend.seat.name + " is back up!");
		raise(friend, slot, Room.Rise.HELPED, now);
	}

	/** Gets this player up where they lie, if they have fallen, as a friend would. Call it between two beats. */
	public void help(String name) {
		Player p = playing(name);
		if (p != null && p.down && !p.dying) raise(p, lobby.slotOf(p.session), Room.Rise.HELPED, time);
	}

	private void raise(Player p, Lobby.Slot slot, Room.Rise how, long now) {
		questions.forget(p.hero);
		p.down = p.dying = false;
		p.riseAt = p.anewAt = 0;
		if (how == Room.Rise.STAIRS) p.seat.respawns++;
		boolean easy = Settings.difficulty() == Difficulty.EASY;
		boolean leaves = how == Room.Rise.ANKH || how == Room.Rise.STAIRS && !easy;
		try {
			boolean out = false;
			for (Room r : lobby.rooms()) out |= r.holdsPack(p.hero);
			Backpack pack = slot.room().raise(p.hero, how, easy, out, new Backpack(p.hero, p.seat.name));
			broadcasters.get(slot.room()).forget(p.hero.id());
			startOver(p);
			show(p.session, slot, now);
			send(p.session, new Messages.Respawn(0));
			say(p, GLog.POSITIVE + "You are back on your feet." + (pack != null ? " The rest of your things are in your backpack, where you fell."
					: leaves ? " The rest of your things are still in your backpack, where it was." : ""));
		} catch (RuntimeException e) {
			failures++;
			Game.reportException(e);
			e.printStackTrace();
			leave(p.session, WsFrame.CLOSE_GOING_AWAY, "Getting back up broke");
		}
		party();
		saveSoon();
	}

	/** When nobody is left who could go on or help, the run is lost and the next one starts. */
	private void over(long now) {
		if (!won && Rules.now().open()) return; // it goes on, whoever falls
		boolean lost = won || !players.isEmpty();
		if (!won) {
			for (Player p : players.values()) lost &= p.down && !p.dying && p.riseAt == 0;
			for (Seat s : away.values()) lost &= !s.hero.isAlive();
		}
		if (!lost) {
			overAt = 0;
			return;
		}
		if (overAt == 0) {
			overAt = now + OVER_MS;
			for (Player p : players.values()) say(p, GLog.NEGATIVE + "Everyone has fallen, and the run is lost. A new one starts in " + OVER_MS / 1000 + " seconds.");
			forgetSave();
		} else if (now >= overAt) {
			overAt = 0;
			won = false;
			trips.clear();
			risen.clear();
			lobby.restart();
			broadcasters.clear();
			away.clear();
			lobby.together(players.size(), () -> {
				for (Player p : new ArrayList<>(players.values())) again(p, now);
			});
			party();
			saveSoon();
		}
	}

	/** Gives a player whose hero is lost another, in the same public dungeon. */
	private void anew(Player p, long now) {
		trips.remove(p.hero);
		risen.remove(p.hero);
		lobby.drop(p.session);
		again(p, now);
		party();
		saveSoon();
	}

	/** Closes the floors of dead bosses a while after everybody has left them. The next to come finds them as they first were. */
	private void bosses(long now) {
		slain.keySet().retainAll(lobby.rooms());
		for (Lobby.Slot slot : lobby.slots()) {
			Room room = slot.room();
			if (!room.slain()) continue;
			long since = slain.computeIfAbsent(room, r -> now);
			if (slot.size() > 0 || now - since < BOSS_MS || packs(room)) continue;
			lobby.close(slot);
			announce("Something stirs again on floor " + room.depth() + ".");
			saveSoon();
		}
	}

	/** Whether somebody's backpack still lies here. */
	private boolean packs(Room room) {
		for (Player p : players.values()) if (room.holdsPack(p.hero)) return true;
		for (Seat s : away.values()) if (room.holdsPack(s.hero)) return true;
		return false;
	}

	/** Gives a player of the last run a new hero of the same class in the next one. */
	private void again(Player p, long now) {
		questions.forget(p.hero);
		Lobby.Slot slot = lobby.join(p.session, p.seat.cls);
		Seat seat = new Seat(p.seat.name, p.seat.cls, slot.heroOf(p.session));
		seat.owner = p.seat.owner;
		Player again = new Player(p.session, seat, now);
		startOver(again);
		players.put(p.session, again);
		show(p.session, slot, now);
		say(again, GLog.POSITIVE + (Rules.now().open() ? "A new hero sets out." : "A new run begins."));
	}

	private void say(Player p, String line) { send(p.session, new Messages.Event(new Messages.Text(line))); }

	// ---- saving ----

	private void saveSoon() { saveDue = true; }

	private void where(Player p) {
		Lobby.Slot slot = lobby.slotOf(p.session);
		if (slot == null) return;
		p.seat.depth = slot.room().depth();
		p.seat.branch = slot.room().branch();
	}

	// ---- for the console ----

	/** Who was sent away: where from, and the fingerprint of their secret. */
	record Gone(String address, String owner) {}

	/** Everyone here and everyone whose hero is kept, one to a line. */
	List<String> people(boolean addresses) {
		List<String> out = new ArrayList<>();
		out.add(count() + " of " + most + " players" + (title.isEmpty() ? "" : " in " + title) + ", port " + port());
		for (Lobby.Slot slot : lobby.slots()) {
			for (Session s : slot.players()) {
				Hero h = slot.heroOf(s);
				out.add("  " + s.name() + ", " + h.heroClass.name().toLowerCase(java.util.Locale.ROOT) + ", level " + h.lvl + ", floor " + slot.room().depth() + (h.isAlive() ? "" : ", fallen") + (addresses ? ", from " + s.conn().address() : ""));
			}
		}
		for (Guest g : guests) out.add("  " + g.session.name() + ", in the lobby" + (addresses ? ", from " + g.session.conn().address() : ""));
		for (Seat s : away.values()) out.add("  " + s.name + ", away, floor " + s.depth);
		return out;
	}

	/** Sends a player away, or returns null when there is none of that name. Their hero is kept. */
	Gone kick(String name, String why) {
		Guest g = guest(name);
		if (g != null) {
			Gone gone = new Gone(g.session.conn().address(), Seat.print(g.token));
			dismiss(g, why);
			announce(capital(g.session.name()) + " was removed from the game.");
			return gone;
		}
		Player p = playing(name);
		if (p == null) return null;
		Gone gone = new Gone(p.session.conn().address(), p.seat.owner);
		leave(p.session, WsFrame.CLOSE_POLICY, why);
		announce(capital(p.seat.name) + " was removed from the game.");
		return gone;
	}

	/** The fingerprint of whoever uses this name, here or away. Null when nobody does. */
	String ownerOf(String name) {
		Guest g = guest(name);
		if (g != null) return g.owner;
		Player p = playing(name);
		Seat s = p != null ? p.seat : away.get(Seat.key(name));
		return s == null ? null : s.owner;
	}

	/** Tells a player whose rights are new, and everyone's window. */
	void opsChanged(String name, String line) {
		Guest g = guest(name);
		Player p = playing(name);
		if (g != null) answer(g.session).accept(line);
		else if (p != null) answer(p.session).accept(line);
		party();
	}

	private static Consumer<String> answer(Session s) { return line -> send(s, new Messages.Event(new Messages.Text(GLog.HIGHLIGHT + line))); }

	/** For a player who has lost their secret: the next to join under the name gets the hero. */
	boolean release(String name) {
		Seat s = away.get(Seat.key(name));
		if (s == null) return false;
		s.owner = "";
		return true;
	}

	void announce(String text) { everyone(new Messages.Event(new Messages.Text(GLog.HIGHLIGHT + text))); }

	boolean saveNow() {
		save();
		return file != null && !saveFailed && Files.exists(file);
	}

	/** Writes the whole run down, unless it is lost or nobody has played yet. */
	private void save() {
		savedAt = time;
		saveDue = false;
		if (file == null || overAt > 0 || solo != null && !solo.begun()) return;
		List<Seat> seats = new ArrayList<>(away.values());
		for (Player p : players.values()) {
			where(p);
			seats.add(p.seat);
		}
		if (seats.isEmpty()) return;
		try {
			RunSave.write(file, lobby.rooms(), seats);
			if (solo != null) solo.write(lobby.rooms(), seats);
			saveFailed = false;
		} catch (IOException | RuntimeException e) {
			Game.reportException(e);
			e.printStackTrace();
			if (!saveFailed) for (Player p : players.values()) say(p, GLog.WARNING + NOT_SAVED);
			saveFailed = true;
		}
	}

	private void forgetSave() {
		if (file == null) return;
		try {
			Files.deleteIfExists(file);
			if (solo != null) solo.forget();
		} catch (IOException e) {
			Game.reportException(e);
		}
	}

	private void dropLost(long now) {
		for (Player p : new ArrayList<>(players.values())) {
			if (p.session.lost()) leave(p.session, WsFrame.CLOSE_NORMAL, "gone");
			else if (now - p.heard > SILENT_MS) leave(p.session, WsFrame.CLOSE_POLICY, "Timed out");
		}
	}

	private void leave(Session s, int code, String reason) {
		Player gone = players.remove(s);
		if (gone == null) return;
		s.close(code, reason);
		tell(gone.seat.name + " has left (" + reason + ").");
		((RtHero) gone.hero).spdcoop$afk(false);
		questions.forget(gone.hero);
		trips.remove(gone.hero);
		risen.remove(gone.hero);
		where(gone);
		try {
			lobby.drop(s);
		} catch (RuntimeException e) {
			Game.reportException(e); // their floor broke; the hero is still theirs
			e.printStackTrace();
		}
		away.put(Seat.key(gone.seat.name), gone.seat);
		while (away.size() > MAX_AWAY) away.remove(away.keySet().iterator().next());
		party();
		saveSoon();
	}

	/** Tells everyone who is playing, how they are, and on which floor. */
	private void party() { party(true); }

	/** Without {@code always} only if something is new, and not too often. */
	private void party(boolean always) {
		if (!always && time - partyAt < PARTY_MS) return;
		partyAt = time;
		List<Messages.Party.Member> all = new ArrayList<>();
		for (Lobby.Slot slot : lobby.slots()) {
			for (Session s : slot.players()) {
				Hero h = slot.heroOf(s);
				all.add(new Messages.Party.Member(s.id(), h.id(), s.name(), h.heroClass.name(), h.tier(), h.HP, h.HT, h.lvl, h.exp, h.maxExp(), slot.room().depth(), h.isAlive(), players.get(s).afk, false, op(players.get(s).seat.owner)));
			}
		}
		for (Guest g : guests) all.add(new Messages.Party.Member(g.session.id(), 0, g.session.name(), g.cls.name(), 0, 0, 0, 0, 0, 0, 0, true, false, g.ready, op(g.owner)));
		all.sort(Comparator.comparingInt(Messages.Party.Member::playerId));
		if (!always && all.equals(party)) return;
		party = all;
		everyone(new Messages.Party(gathering(), all));
	}

	// ---- playing ----

	private void listen(Player p, long now) {
		List<Message> in = p.session.take();
		if (in.isEmpty()) return;
		p.heard = now;
		if (in.size() > MAX_PER_BEAT) {
			leave(p.session, WsFrame.CLOSE_POLICY, "Too many messages");
			return;
		}
		Lobby.Slot slot = lobby.slotOf(p.session);
		Room room = slot.room();
		for (Message m : in) {
			if (m instanceof Messages.Order o && (o.what() == Messages.Order.PAUSE || o.what() == Messages.Order.GO_ON)) {
				p.paused = o.what() == Messages.Order.PAUSE; // never one too many, or time would stay as it is
				continue;
			}
			if (!p.orders.take(now)) continue;
			if (m instanceof Messages.Ping x) send(p.session, new Messages.Pong(now, x.clientTime()));
			else if (m instanceof Messages.Chat x) chat(p.session, p.seat.owner, p.lines, x.text());
			else room.withHero(p.hero, () -> attempt(p, () -> input(p, room.level(), m)));
		}
	}

	/** Carries out what one player asked for. If a rule breaks over it, only that order is lost. */
	private void attempt(Player p, Runnable what) {
		try {
			what.run();
		} catch (RuntimeException e) {
			failures++;
			Game.reportException(e);
			e.printStackTrace();
			questions.forget(p.hero);
			send(p.session, new Messages.Event(new Messages.Text(GLog.WARNING + "That went wrong on the host's side.")));
		}
	}

	/** Whoever has the dungeon to themselves may stop time by opening a window, as in solo play. */
	private boolean paused() { return players.size() == 1 && players.values().iterator().next().paused; }

	/** Orders lost to a broken rule so far. */
	public int failures() { return failures; }

	private void input(Player p, Level level, Message m) {
		Hero h = p.hero;
		RtHero r = (RtHero) h;
		HeroInput in = r.spdcoop$input();
		int w = level.width();
		// Said in the lobby, just before the game started.
		if (m instanceof Messages.Order o && (o.what() == Messages.Order.ENTER || o.what() >= Messages.Order.READY)) return;
		if (p.away && (m instanceof Messages.Move || m instanceof Messages.Act)) return;
		if (p.afk && (m instanceof Messages.Move || m instanceof Messages.Act || m instanceof Messages.UseItem
				|| m instanceof Messages.Attack a && a.pressed() || m instanceof Messages.Order o && o.what() != Messages.Order.TALENT)) {
			back(p);
			if (m instanceof Messages.Order o && o.what() == Messages.Order.AFK) return;
		}
		if (m instanceof Messages.Move x) {
			p.wish = new Messages.Act(h.pos % w + Integer.signum(x.dx()), h.pos / w + Integer.signum(x.dy()));
		} else if (m instanceof Messages.Act x) {
			p.wish = x;
		} else if (m instanceof Messages.Order x && x.what() == Messages.Order.ARRIVED) {
			p.away = false;
		} else if (m instanceof Messages.UseItem || m instanceof Messages.Order o && o.what() != Messages.Order.TALENT) {
			// A held stick asks for a step many times a second, which must not take its place.
			p.order = m;
			p.wish = null;
		} else if (m instanceof Messages.Order x) {
			Orders.talent(h, x.name());
		} else if (m instanceof Messages.Slot x) {
			Orders.slot(h, x.slot(), x.itemId());
		} else if (m instanceof Messages.Choose x) {
			questions.answer(h, x.questionId(), x.choice());
		} else if (m instanceof Messages.Attack x) {
			in.held = x.pressed();
			if (x.pressed()) r.spdcoop$presses().press(RealTime.world(), r.spdcoop$tapped());
		} else if (m instanceof Messages.Target x) {
			Actor at = Actor.findById(x.actorId());
			if (at instanceof Hero friend && friend != h) p.order = x;
			else r.spdcoop$tapped(at instanceof Mob ? x.actorId() : -1);
		} else if (m instanceof Messages.Mode x) {
			in.mode = x.mode();
		}
		// Anything else is a message only a server sends, and is ignored.
	}

	/** The player goes away from the keyboard, unless their hero is needed. Call it with that hero current. */
	private void afk(Player p) {
		if (p.down || Pace.threatened(p.hero)) {
			say(p, GLog.WARNING + "Not while an enemy is near.");
			return;
		}
		questions.cancel(p.hero);
		p.afk = true;
		((RtHero) p.hero).spdcoop$afk(true);
		everyone(new Messages.Event(new Messages.Text(GLog.HIGHLIGHT + capital(p.seat.name) + " is AFK.")));
		party();
	}

	private void back(Player p) {
		p.afk = false;
		((RtHero) p.hero).spdcoop$afk(false);
		lobby.slotOf(p.session).room().back(p.hero);
		everyone(new Messages.Event(new Messages.Text(GLog.POSITIVE + capital(p.seat.name) + " is back.")));
		party();
	}

	private static String capital(String name) { return name.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + name.substring(1); }

	private static int cell(Level level, int x, int y) {
		return x < 0 || y < 0 || x >= level.width() || y >= level.height() ? -1 : x + y * level.width();
	}

	/** Starts what the player asked for, as soon as the hero can do something new. */
	private void act(Player p) {
		Hero h = p.hero;
		if (p.wish == null && p.order == null) return;
		if (!h.isAlive()) {
			p.wish = p.order = null;
			return;
		}
		if (!h.ready && !(p.order == null && NextInput.open(h))) {
			// Busy with an earlier order: finish the current step of it, then take this one.
			NextInput.drop(h);
			if (h.curAction != null) h.interrupt();
			return;
		}
		Message wish = p.order != null ? p.order : p.wish;
		if (p.order != null) p.order = null;
		else p.wish = null;
		p.helps = null;
		if (wish instanceof Messages.Target x) {
			strike(p, x.actorId());
			return;
		}
		if (wish instanceof Messages.UseItem x) {
			questions.cancel(h);
			Orders.use(h, x);
			return;
		}
		if (wish instanceof Messages.Order x && x.what() == Messages.Order.AFK) {
			afk(p);
			return;
		}
		if (wish instanceof Messages.Order x) {
			questions.cancel(h);
			Orders.order(h, x);
			return;
		}
		Messages.Act at = (Messages.Act) wish;
		int cell = cell(Dungeon.level, at.x(), at.y());
		if (cell < 0) return;
		p.helps = Actor.findChar(cell) instanceof Mob ? null : fallenAt(cell);
		if (p.helps != null) {
			// Rather than what else is there: stairs they fell on, or things they lie on.
			if (cell == h.pos) return;
			h.curAction = new HeroAction.Move(cell);
			h.lastAction = null;
			NextInput.begin(h);
			return;
		}
		// In the middle of a step this takes the place of what was to come after it.
		if (h.handle(cell)) NextInput.begin(h);
	}

	/** Hits a friend. Only ever because the player picked them by hand, and only with attacks by hand. */
	private void strike(Player p, int id) {
		Hero h = p.hero;
		if (p.afk) {
			back(p);
			return;
		}
		if (((RtHero) h).spdcoop$input().mode != AttackMode.MANUAL || !(Actor.findById(id) instanceof Hero friend)) return;
		Player other = player(friend);
		if (other == null || other.down || other.afk || !friend.isAlive() || !h.canAttack(friend)) return;
		h.curAction = new HeroAction.Attack(friend);
		h.lastAction = null;
		NextInput.begin(h);
	}

	private void report(Lobby.Slot slot) {
		Room room = slot.room();
		List<Messages.Delta.Change> news = new ArrayList<>();
		byte[][] floor = new byte[1][];
		room.withGlobals(() -> {
			news.addAll(broadcasters.get(room).changes(room));
			floor[0] = room.news().changes(room.level());
		});
		for (Session s : slot.players()) {
			for (Shown e : events) {
				if (e.floor() != room.level() || e.event() instanceof Messages.Sound && !sees(slot.heroOf(s), e.about())) continue;
				send(s, new Messages.Event(e.event()));
			}
			if (floor[0] != null) send(s, new Messages.Floor(floor[0]));
			if (!news.isEmpty()) send(s, new Messages.Delta(news));
			if (beats % NEWS_BEATS == 0) room.withHero(slot.heroOf(s), () -> news(players.get(s)));
		}
	}

	private void show(Messages.GameEvent e) { events.add(new Shown(e, Dungeon.level, Dungeon.hero)); }

	private static boolean sees(Hero h, Hero about) {
		return h == about || about == null || h.fieldOfView != null && about.pos < h.fieldOfView.length && h.fieldOfView[about.pos];
	}

	/** Something that cannot be saved spoils one player's news, not the game of everyone on the floor. */
	private void news(Player p) {
		try {
			own(p);
			p.stale = false;
		} catch (RuntimeException e) {
			if (p.stale) return;
			p.stale = true;
			attempt(p, () -> { throw e; });
		}
	}

	/** Tells a player what changed about their own hero. Call it with that hero current. */
	private void own(Player p) {
		Bundle bag = Carried.bag(p.hero);
		String is = bag.toString();
		if (!is.equals(p.bag)) {
			p.bag = is;
			send(p.session, new Messages.Bag(Saves.bytes(bag)));
		}
		Bundle self = Carried.self(p.hero);
		is = self.toString();
		if (!is.equals(p.self)) {
			p.self = is;
			send(p.session, new Messages.Self(Carried.stamped(self)));
		}
	}

	/** To the player of this hero, if it has one. */
	private void tell(Hero h, Message m) {
		for (Player p : players.values()) if (p.hero == h) send(p.session, m);
	}

	/** To those in the dungeon and in the lobby. */
	private void everyone(Message m) {
		for (Session s : lobby.players()) send(s, m);
		for (Guest g : guests) send(g.session, m);
	}

	private void chat(Session from, String owner, Allowance lines, String text) {
		String line = text.replaceAll("\\p{Cntrl}+", " ").strip();
		if (line.isEmpty() || line.length() > Protocol.CHAT_MAX) return;
		if (!lines.take(time)) {
			send(from, new Messages.Event(new Messages.Text(GLog.WARNING + "You are writing too fast. That line was not sent.")));
			return;
		}
		if (line.startsWith("/") && console != null) {
			if (op(owner)) console.run(line.substring(1), from.name(), answer(from));
			else send(from, new Messages.Event(new Messages.Text(GLog.WARNING + "Only operators can use commands.")));
			return;
		}
		everyone(new Messages.ChatMessage(from.id(), from.name(), line));
		tell(from.name() + ": " + line);
	}

	/** A failed send marks the session lost; {@link #dropLost} cleans up on the next beat. */
	private static void send(Session s, Message m) {
		if (s.lost()) return;
		try {
			s.send(m);
		} catch (IOException e) {
			// marked lost by the session
		}
	}

	private static HeroClass heroClass(String name) {
		for (HeroClass c : HeroClass.values()) if (c.name().equals(name)) return c;
		return null;
	}

	private static boolean same(String a, String b) {
		return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}
}
