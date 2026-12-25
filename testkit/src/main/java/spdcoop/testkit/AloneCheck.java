package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.watabou.utils.FileUtils;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.realtime.RtActor;
import spdcoop.server.GameServer;
import spdcoop.server.Room;
import spdcoop.server.SoloRun;
import spdcoop.server.headless.Stage;

/** Friends join a run that was played alone, and afterwards its player goes on alone. */
final class AloneCheck {
	private static final int SLOT = 3;
	private static final Path OTHERS = Path.of("saves", "check", "coop-game3.dat");

	private final NetCheck.Check check;
	private final Path folder = FileUtils.getFileHandle(GamesInProgress.gameFolder(SLOT)).file().toPath().toAbsolutePath();
	private final List<NetCheck.Client> clients = new ArrayList<>();
	private GameServer server;
	private long now = 1_000_000;

	private AloneCheck(NetCheck.Check check) { this.check = check; }

	static void run(NetCheck.Check check) {
		int slot = GamesInProgress.curSlot;
		AloneCheck c = new AloneCheck(check);
		try {
			Files.deleteIfExists(OTHERS);
			c.play();
		} catch (Exception e) {
			e.printStackTrace();
			check.check("friends join a run that was played alone", false, e.toString());
		} finally {
			if (c.server != null) c.server.close();
			GamesInProgress.curSlot = slot;
		}
	}

	private void play() throws Exception {
		solo();
		String had = state(), floors = files().keySet().toString();
		Map<String, byte[]> before = files();

		// The server starts, but nobody comes: the slot is not touched.
		open();
		until(5, () -> false);
		server.close();
		check.check("a run that nobody joined after all is as it was", same(before, files()), "");

		open();
		NetCheck.Client ann = join("ann", "WARRIOR"), bob = join("bob", "MAGE");
		Hero a = hero(ann), b = hero(bob);
		Room room = room(ann);
		String is = state(room, a);
		check.check("friends join a run that was played alone", is.equals(had) && room == room(bob) && b.heroClass == HeroClass.MAGE && server.lobby().rooms().size() == 2 && server.failures() == 0,
				"was " + had + "\nis  " + is + ", " + server.lobby().rooms().size() + " floors");
		until(400, () -> false);
		room.withHero(a, () -> {
			Dungeon.gold += 50;
			new PotionOfHealing().collect();
		});
		room.withHero(b, () -> b.STR = 17);
		float clock = room.clock();
		until(5, () -> false);
		String left = state(room, a);
		leave();
		load();
		String alone = state();
		float slowest = 0;
		for (Mob m : Dungeon.level.mobs) slowest = Math.max(slowest, ((RtActor) m).spdcoop$rtTime() - ((RtActor) Dungeon.hero).spdcoop$rtTime());
		check.check("afterwards its player goes on alone", alone.equals(left) && !left.equals(had) && files().keySet().toString().equals(floors) && clock > 5 && slowest < 5,
				"was " + left + "\nis  " + alone + "\nclock was " + clock + ", the slowest waits " + slowest + ", " + files().keySet());

		// Alone the run goes on for a bit, and then the friend is back with the hero they had, on another seat.
		Dungeon.gold += 7;
		save();
		String later = state();
		open();
		ann = join("ann", "WARRIOR");
		Room on = room(ann);
		ann.send(new Messages.Order(Messages.Order.PAUSE, ""));
		until(10, () -> false);
		float stood = on.clock();
		until(80, () -> false);
		boolean still = on.clock() == stood;
		ann.send(new Messages.Order(Messages.Order.GO_ON, ""));
		until(80, () -> false);
		boolean ran = on.clock() > stood + 1;
		ann.send(new Messages.Order(Messages.Order.PAUSE, ""));
		bob = join("bob", "ROGUE");
		float with = on.clock();
		until(80, () -> false);
		check.check("a window stops time only for a player who is there alone", still && ran && on.clock() > with + 1, "still " + still + ", ran " + ran + ", with a friend " + (on.clock() - with));
		check.check("a friend who comes back has the hero they had", state(room(ann), hero(ann)).equals(later) && hero(bob).heroClass == HeroClass.MAGE && hero(bob).STR == 17,
				"was " + later + "\nis  " + state(room(ann), hero(ann)) + "; " + hero(bob).heroClass + " with " + hero(bob).STR);

		// Everybody falls, and the slot is empty.
		Hero a2 = hero(ann), b2 = hero(bob);
		Room r = room(ann);
		boolean over = false;
		for (int i = 0; i < 40 && !over; i++) {
			for (Hero h : List.of(a2, b2)) if (h.isAlive()) r.withHero(h, () -> h.damage(9000, new com.shatteredpixel.shatteredpixeldungeon.items.Gold()));
			over = until(100, () -> Files.isRegularFile(folder.resolve("game.dat")) && folder.resolve("game.dat").toFile().length() <= 1);
			if (over) break;
			for (NetCheck.Client c : clients) if (hero(c) != null) {
				Hero h = hero(c);
				if (c == ann) a2 = h;
				else b2 = h;
				r = room(c);
			}
		}
		check.check("a run that is lost together is gone from its slot", over && files().keySet().equals(java.util.Set.of("game.dat")), files().keySet().toString());
		leave();
	}

	/** Two floors, something in the bag, and a slot with something that is used up. */
	private void solo() throws Exception {
		GamesInProgress.curSlot = SLOT;
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		FileUtils.deleteDir(GamesInProgress.gameFolder(SLOT));
		Actor.clear();
		Dungeon.seed = 777;
		Dungeon.init();
		for (int depth = 1; depth <= 2; depth++) {
			Dungeon.depth = depth;
			Dungeon.branch = 0;
			Hero h = Dungeon.hero;
			Actor.clear();
			Level level = Dungeon.newLevel();
			Dungeon.hero = h;
			Stage.enter(level);
			h.pos = level.getTransition(null).cell();
			Actor.init();
			if (depth == 2) {
				Dungeon.gold = 123;
				PotionOfHealing p = new PotionOfHealing();
				p.collect();
				h.HP = h.HT = 500; // lives through the check
				h.STR = 12;
			}
			save();
		}
	}

	/** {@code Dungeon.saveAll} without a window does nothing. */
	private static void save() throws Exception {
		Actor.fixTime();
		Dungeon.saveGame(SLOT);
		Dungeon.saveLevel(SLOT);
	}

	private void load() throws Exception {
		GamesInProgress.curSlot = SLOT;
		Dungeon.loadGame(SLOT);
		Level level = Dungeon.loadLevel(SLOT);
		Stage.enter(level);
		Actor.init();
	}

	/** What the run on this thread is like. */
	private static String state() { return state(Dungeon.hero); }

	private static String state(Hero h) {
		List<String> slots = new ArrayList<>();
		for (int i = 0; i < 6; i++) slots.add(Dungeon.quickslot.getItem(i) == null ? "-" : Dungeon.quickslot.getItem(i).getClass().getSimpleName());
		return "floor " + Dungeon.depth + ", " + h.heroClass + " level " + h.lvl + " strength " + h.STR + ", " + Dungeon.gold + " gold, slots " + slots + ", " + NetCheck.list(h) + ", seed " + Dungeon.seed;
	}

	private static String state(Room room, Hero h) {
		String[] out = {null};
		room.withHero(h, () -> out[0] = state(h));
		return out[0];
	}

	private Map<String, byte[]> files() throws Exception {
		Map<String, byte[]> out = new TreeMap<>();
		try (Stream<Path> all = Files.list(folder)) {
			for (Path p : all.toList()) out.put(p.getFileName().toString(), Files.readAllBytes(p));
		}
		return out;
	}

	private static boolean same(Map<String, byte[]> a, Map<String, byte[]> b) {
		return a.keySet().equals(b.keySet()) && a.keySet().stream().allMatch(k -> Arrays.equals(a.get(k), b.get(k)));
	}

	private void open() throws Exception {
		server = new GameServer(0, InetAddress.getLoopbackAddress(), "", 4242, OTHERS, false, new SoloRun(folder, "Ann", GameServer.fingerprint("secret of ann")));
	}

	private void leave() {
		for (NetCheck.Client c : clients) c.conn.close(1000, "");
		clients.clear();
		server.close();
		server = null;
	}

	private NetCheck.Client join(String name, String cls) throws Exception {
		NetCheck.Client c = new NetCheck.Client(server.port(), name, "", Protocol.VERSION, cls);
		c.watchFloor = true;
		clients.add(c);
		if (!until(2000, () -> c.refused != null || c.party > 0 && c.bags > 0) || c.refused != null) throw new IllegalStateException(name + " did not get in: " + c.refused);
		return c;
	}

	private Room room(NetCheck.Client c) {
		for (Room r : server.lobby().rooms()) for (Hero h : r.heroes()) if (h.id() == c.welcome.heroId()) return r;
		return null;
	}

	private Hero hero(NetCheck.Client c) {
		for (Room r : server.lobby().rooms()) for (Hero h : r.heroes()) if (h.id() == c.welcome.heroId()) return h;
		return null;
	}

	private boolean until(int beats, BooleanSupplier done) throws Exception {
		for (int i = 0; i < beats; i++) {
			if (i % 80 == 79) for (NetCheck.Client c : clients) if (!c.conn.closed()) c.send(new Messages.Ping(now));
			server.beat(now += 25);
			for (NetCheck.Client c : clients) c.read();
			if (done.getAsBoolean()) return true;
			Thread.sleep(1);
		}
		return false;
	}
}
