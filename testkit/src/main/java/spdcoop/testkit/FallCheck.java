package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Invulnerability;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.LostInventory;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Paralysis;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.PhysicalEmpower;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Regeneration;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.items.Ankh;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.LostBackpack;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.watabou.noosa.Game;
import com.watabou.utils.PathFinder;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import spdcoop.api.Difficulty;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.realtime.RtActor;
import spdcoop.realtime.Settings;
import spdcoop.server.GameServer;
import spdcoop.server.Lobby;
import spdcoop.server.Room;
import spdcoop.server.RunSave;
import spdcoop.server.headless.Stage;

/** Heroes fall, get up, leave, come back, and outlive the host program; and in the end a run is lost. */
final class FallCheck {
	private static final Path SAVE = Path.of("saves", "check", "run.dat");

	private final NetCheck.Check check;
	private GameServer server;
	private final List<NetCheck.Client> clients = new ArrayList<>();
	private long now = 1_000_000;

	private FallCheck(NetCheck.Check check) throws IOException {
		this.check = check;
		Files.deleteIfExists(SAVE);
		server = open(false);
	}

	private static GameServer open(boolean resume) throws IOException {
		return new GameServer(0, InetAddress.getLoopbackAddress(), "", 4242, SAVE, resume);
	}

	interface Story { void play(FallCheck f) throws Exception; }

	static void run(NetCheck.Check check, Story story) {
		Difficulty before = Settings.difficulty();
		try {
			FallCheck f = new FallCheck(check);
			try {
				story.play(f);
			} finally {
				for (NetCheck.Client c : f.clients) c.conn.close(1000, "");
				f.server.close();
				Files.deleteIfExists(SAVE);
			}
		} catch (Exception e) {
			e.printStackTrace();
			check.check("heroes fall and get up", false, e.toString());
		} finally {
			Settings.difficulty(before);
		}
	}

	void check(String what, boolean ok, String detail) { check.check(what, ok, detail); }

	/** Orders that a broken rule has cost so far. */
	int failures() { return server.failures(); }

	/** The host program ends and starts again. Everybody has to join anew. */
	void restart() throws Exception {
		for (NetCheck.Client c : clients) c.conn.close(1000, "");
		clients.clear();
		server.close();
		server = open(true);
	}

	boolean until(int beats, BooleanSupplier done) throws IOException, InterruptedException {
		for (int i = 0; i < beats; i++) {
			if (i % 80 == 79) for (NetCheck.Client c : clients) if (!c.conn.closed()) c.send(new Messages.Ping(now));
			server.beat(now += 25);
			for (NetCheck.Client c : clients) c.read();
			if (done.getAsBoolean()) return true;
			Thread.sleep(1);
		}
		return false;
	}

	NetCheck.Client join(String name, String cls) throws IOException, InterruptedException {
		NetCheck.Client c = new NetCheck.Client(server.port(), name, "", Protocol.VERSION, cls);
		c.watchFloor = true;
		clients.add(c);
		until(2000, () -> c.refused != null || c.party > 0 && c.bags > 0);
		until(20, () -> false);
		return c;
	}

	private void leave(NetCheck.Client c) throws IOException, InterruptedException {
		int n = server.lobby().playerCount();
		c.conn.close(1000, "bye");
		clients.remove(c);
		until(400, () -> server.lobby().playerCount() == n - 1);
	}

	Room room(int id) {
		for (Lobby.Slot s : server.lobby().slots()) for (Hero h : s.heroes()) if (h.id() == id) return s.room();
		return null;
	}

	Hero hero(NetCheck.Client c) {
		for (Lobby.Slot s : server.lobby().slots()) for (Hero h : s.heroes()) if (h.id() == c.welcome.heroId()) return h;
		return null;
	}

	/** Wands go on charging after a fall, and paralysis is short while nobody is near. */
	void mage() throws Exception {
		Settings.difficulty(Difficulty.NORMAL);
		NetCheck.Client m = join("mia", "MAGE");
		Hero h = hero(m);
		Room room = room(h.id());
		StairsCheck.calm(room);
		WandOfFrost loose = new WandOfFrost();
		room.withHero(h, () -> loose.identify().collect());
		Wand staff = h.belongings.weapon() instanceof MagesStaff s ? NetCheck.inside(s) : null;

		until(1200, () -> false); // the floor's clock has to have run for a while
		int fell = h.pos, floors = m.floors;
		room.withHero(h, () -> h.damage(5000, new Gold()));
		boolean up = until(700, () -> m.floors > floors);
		until(20, () -> false);
		boolean kept = charges(staff);
		boolean waits = !charges(loose);
		room.withHero(h, () -> h.pos = fell);
		until(20, () -> false);
		if (room.level().heaps.get(fell) != null) m.send(new Messages.Act(fell % room.level().width(), fell / room.level().width()));
		boolean got = until(400, () -> h.buff(LostInventory.class) == null);
		boolean staffOn = charges(staff), looseOn = charges(loose);
		check.check("staff and wands charge again after a fall", up && kept && waits && got && staffOn && looseOn,
				"up " + up + ", staff at the stairs " + kept + ", wand left behind " + waits + ", picked up " + got + ", then staff " + staffOn + ", wand " + looseOn);

		// Helped up by a friend, the kept gear charges on the way up too.
		StairsCheck.calm(room);
		NetCheck.Client f = join("finn", "WARRIOR");
		Hero helper = hero(f);
		int down = h.pos;
		room.withHero(h, () -> h.damage(5000, new Gold()));
		until(20, () -> false);
		int was = m.floors;
		stepOnto(room, f, helper, down);
		boolean arose = until(400, () -> m.floors > was);
		until(20, () -> false);
		boolean onStaff = charges(staff), onLoose = charges(loose);
		boolean handed = h.buff(LostInventory.class) == null;
		String wrong = differs();
		check.check("a friend's help charges kept wands on the way up", arose && onStaff && onLoose && handed && wrong == null,
				"up " + arose + ", staff " + onStaff + ", wand " + onLoose + ", all in hand " + handed + (wrong == null ? "" : ", " + wrong));
		leave(f);

		float alone = stiff(room, h);
		join("ned", "WARRIOR");
		float beside = stiff(room, h);
		check.check("ten turns of paralysis take about three seconds with no enemy near, alone or not", alone < 3.6f && alone > 2 && beside < 4 && beside > 2,
				String.format("alone %.2f s, beside a friend %.2f s", alone, beside));
	}

	private boolean charges(Wand w) throws Exception {
		w.curCharges = 0;
		w.partialCharge = 0;
		until(100, () -> false);
		return w.curCharges > 0 || w.partialCharge > 0;
	}

	/** Seconds that ten turns of paralysis hold a hero. */
	private float stiff(Room room, Hero h) throws Exception {
		room.withHero(h, () -> Buff.affect(h, Paralysis.class, Paralysis.DURATION));
		int[] beats = {0};
		until(1200, () -> ++beats[0] > 0 && h.paralysed == 0);
		return beats[0] / 40f;
	}

	void play() throws Exception {
		Settings.difficulty(Difficulty.NORMAL);
		NetCheck.Client a = join("ann", "WARRIOR"), b = join("bob", "MAGE");
		Hero ha = hero(a), hb = hero(b);
		Room room = room(ha.id());
		Level l = room.level();
		int w = l.width();
		StairsCheck.calm(room);
		room.withHero(ha, () -> {
			Dungeon.gold = 12;
			new PotionOfHealing().quantity(2).collect();
			// Away from the stairs, so that getting up there is a move.
			PathFinder.buildDistanceMap(ha.pos, l.passable);
			int[] dist = PathFinder.distance.clone();
			for (int c = 0; c < dist.length; c++) if (dist[c] == 12 && l.heaps.get(c) == null && !l.avoid[c]) ha.pos = c;
			Dungeon.observe();
		});
		until(20, () -> false);

		// The blow lands while the rules are about bob, as a bomb of his would.
		String had = carries(room, ha);
		int seen = count(l.visited), fell = ha.pos, floors = a.floors;
		room.withHero(hb, () -> ha.damage(5000, new Gold()));
		boolean told = until(100, () -> a.respawn == 0 && b.world.get(ha.id())[2] <= 0);
		boolean[] clear = {false};
		room.withGlobals(() -> clear[0] = Actor.findChar(fell) == null);
		check.check("a fallen hero lies there, in nobody's way, with nothing lost or given away", told && clear[0] && count(l.visited) <= seen + 60 && had(ha, had) && b.where.equals(a.where)
				&& l.heaps.get(fell) == null && differs() == null, "told " + told + ", clear " + clear[0] + ", " + differs());

		// As long as bob is there to help, ann waits for him.
		boolean waits = !until(480, () -> a.floors > floors || a.respawn > 0);
		move(b, hb, 2);
		boolean counts = until(20, () -> a.respawn > 0);
		check.check("a fallen hero waits for a friend on their floor, and the countdown starts when none is left", waits && counts, "waits " + waits + ", counts " + counts);
		boolean up = until(450, () -> a.floors > floors);
		int stairs = l.getTransition(null).cell();
		until(60, () -> ha.ready);
		until(20, () -> false);
		Heap pack = l.heaps.get(fell);
		check.check("after ten seconds they get up at the stairs with half their health", up && ha.isAlive() && ha.HP >= ha.HT / 2 && ha.HP <= ha.HT / 2 + 5 && l.distance(ha.pos, stairs) <= 1
				&& ha.ready && a.respawn == 0 && differs() == null, "HP " + ha.HP + " of " + ha.HT + ", " + differs());
		boolean[] kept = {false};
		room.withHero(ha, () -> kept[0] = ha.belongings.weapon() != null && ha.belongings.armor() != null && ha.belongings.getItem(PotionOfHealing.class) == null);
		check.check("they keep weapon and armour, and the rest waits in a backpack", kept[0] && ha.buff(LostInventory.class) != null && pack != null && pack.peek() instanceof LostBackpack
				&& a.own.buff(LostInventory.class) != null, "kept " + kept[0] + ", pack " + pack);

		// Bob cannot take it. Ann can.
		move(b, hb, 1);
		room.withHero(hb, () -> { hb.pos = fell; });
		until(20, () -> false);
		b.send(new Messages.Act(fell % w, fell / w));
		boolean refused = until(400, () -> b.lines.stream().anyMatch(x -> x.contains("Only ann")));
		room.withHero(hb, () -> hb.pos = away(room, fell));
		room.withHero(ha, () -> { ha.pos = fell; });
		until(20, () -> false);
		if (l.heaps.get(fell) != null) a.send(new Messages.Act(fell % w, fell / w));
		boolean got = until(400, () -> ha.buff(LostInventory.class) == null);
		until(20, () -> false);
		check.check("only its owner can pick a backpack up, and then has everything again", refused && got && had(ha, carries(room, ha)) && carries(room, ha).equals(had) && l.heaps.get(fell) == null,
				"refused " + refused + ", got " + got + ", had " + had + ", has " + carries(room, ha));

		helping(room, ha, hb, a, b, had);
		ankhs(room, ha, hb, a, had);
		walledAnkh(room, ha, hb, a, had);
		tenguDoor(room, ha, hb, a, b);

		// Two returns are left after the first one. Then only a friend helps.
		move(b, hb, 2);
		int returns = 0, first = -1;
		for (int i = 0; i < 4; i++) {
			int f = a.floors;
			if (i == 1) {
				first = pack(l);
				room.withHero(ha, () -> ha.pos = away(room, ha.pos)); // the next fall is somewhere else
			}
			a.respawn = -1;
			room.withHero(ha, () -> ha.damage(5000, new Gold()));
			until(20, () -> false);
			if (a.respawn == 0) break;
			if (until(450, () -> a.floors > f)) returns++;
			until(20, () -> false);
		}
		int f = a.floors;
		boolean stays = !until(500, () -> a.floors > f);
		long packs = l.heaps.valueList().stream().mapToLong(h -> h.items.stream().filter(i -> i instanceof LostBackpack).count()).sum();
		check.check("the fourth time nobody gets up alone", returns == 2 && stays && !ha.isAlive(), returns + " more returns");
		check.check("the first backpack stays where it is, and falling again leaves no other", first >= 0 && packs == 1 && pack(l) == first, packs + " backpacks, first at " + first + ", now at " + pack(l));

		move(b, hb, 1);
		// Ann leaves as she lies there, and comes back under the same name, whatever class she picks.
		leave(a);
		boolean gone = until(100, () -> !b.world.containsKey(ha.id()));
		NetCheck.Client twin = join("BOB", "ROGUE");
		clients.remove(twin);
		String thief = stranger("ann");
		NetCheck.Client a2 = join("Ann", "HUNTRESS");
		check.check("whoever comes back under a name gets their hero back", gone && a2.welcome.heroId() == ha.id() && hero(a2) == ha && !ha.isAlive() && a2.respawn == 0 && differs() == null, differs());
		check.check("a hero whose player is away is kept from anyone else", thief != null && thief.contains("belongs to another"), thief);
		check.check("nobody can play under a name that is taken", twin.refused != null && twin.refused.contains("already playing"), twin.refused);
		int f2 = a2.floors;
		stepOnto(room, b, hb, ha.pos);
		up = until(200, () -> a2.floors > f2);
		until(20, () -> false);
		check.check("a friend can still help them up", up && ha.isAlive() && ha.buff(LostInventory.class) != null, "");

		saves(room, ha, hb, a2, b);
	}

	/** Aiden's rules: step onto them on purpose, once the room is clear and no boss fight is on. */
	private void helping(Room room, Hero ha, Hero hb, NetCheck.Client a, NetCheck.Client b, String had) throws Exception {
		Level l = room.level();
		int cell = open(l, ha.pos), n = a.floors;
		room.withHero(ha, () -> {
			ha.pos = cell;
			ha.buff(Hunger.class).affectHunger(-200);
			Buff.affect(ha, Poison.class).set(50);
			Buff.affect(ha, PhysicalEmpower.class).set(5, 5);
		});
		room.withHero(hb, () -> hb.pos = cell - 1);
		until(20, () -> false);
		int hunger = ha.buff(Hunger.class).hunger();
		room.withHero(ha, () -> ha.damage(5000, new Gold()));
		until(20, () -> false);

		// Being there is not enough, however long.
		room.withHero(hb, () -> hb.pos = cell);
		boolean over = !until(200, () -> a.floors > n);
		Rat[] rat = {null};
		room.withGlobals(() -> {
			rat[0] = new Rat();
			rat[0].pos = cell + 1;
			rat[0].state = rat[0].SLEEPING;
			l.mobs.add(rat[0]);
			Stage.dress(rat[0]);
			rat[0].alignment = Char.Alignment.ENEMY;
		});
		b.lines.clear();
		stepOnto(room, b, hb, cell);
		boolean asleep = until(200, () -> b.lines.stream().anyMatch(x -> x.contains("Clear the room first")));
		room.withGlobals(() -> l.mobs.remove(rat[0]));
		l.locked = true;
		stepOnto(room, b, hb, cell);
		boolean boss = until(200, () -> b.lines.stream().anyMatch(x -> x.contains("Finish the boss fight first")));
		l.locked = false;
		check.check("nobody is helped up by accident, beside an enemy or in a boss fight", over && asleep && boss && a.floors == n && !ha.isAlive(),
				"walked over " + over + ", enemy asleep " + asleep + ", boss " + boss);

		// Gas on one side: they get up on the other.
		room.withGlobals(() -> {
			for (int o : new int[] {-l.width() - 1, -l.width(), -l.width() + 1}) Blob.seed(cell + o, 100, ToxicGas.class, l);
		});
		stepOnto(room, b, hb, cell);
		boolean up = until(200, () -> a.floors > n);
		int hp = ha.HP, at = ha.pos, then = ha.buff(Hunger.class) == null ? -1 : ha.buff(Hunger.class).hunger();
		room.withGlobals(() -> l.blobs.get(ToxicGas.class).fullyClear());
		until(20, () -> false);
		room.withGlobals(() -> { for (Hero h : List.of(ha, hb)) if (h.buff(Poison.class) != null) h.buff(Poison.class).detach(); });
		until(20, () -> false);
		check.check("a friend who steps onto them helps them up, with a third of their health and everything they had", up && Math.abs(hp - ha.HT / 3f) <= 1 && at > cell + 1 && l.adjacent(at, cell)
				&& Math.abs(then - hunger) <= 4 && carries(room, ha).equals(had) && ha.buff(LostInventory.class) == null && ha.buff(PhysicalEmpower.class) == null && ha.buff(Regeneration.class) != null && differs() == null,
				"HP " + hp + ", " + (at - cell) + " from there, hunger " + hunger + " to " + then + ", has " + carries(room, ha) + ", " + differs());
	}

	/** Clicks on the cell a friend lies on, from beside it. */
	private void stepOnto(Room room, NetCheck.Client c, Hero h, int cell) throws Exception {
		until(100, () -> h.ready);
		if (h.pos != cell) {
			room.withHero(h, () -> {
				for (int o : PathFinder.NEIGHBOURS8) if (room.level().passable[cell + o] && Actor.findChar(cell + o) == null) h.pos = cell + o;
				Dungeon.observe();
			});
			until(5, () -> false);
		}
		c.send(new Messages.Act(cell % room.level().width(), cell / room.level().width()));
	}

	/** Sends a hero to another floor, with nobody there to meet them. */
	private void move(NetCheck.Client c, Hero h, int depth) throws Exception {
		send(room(h.id()), h, depth);
		until(200, () -> c.snapshot.depth() == depth);
		Room r = room(h.id());
		r.withGlobals(() -> {
			for (Mob m : new ArrayList<>(r.level().mobs)) Actor.remove(m);
			r.level().mobs.clear();
		});
		until(20, () -> false);
	}

	/** The nearest cell with plain floor all around. */
	private static int open(Level l, int from) {
		int best = -1;
		for (int c = 0; c < l.length(); c++) {
			if (!l.insideMap(c) || best >= 0 && l.distance(from, c) >= l.distance(from, best)) continue;
			boolean ok = true;
			for (int o : PathFinder.NEIGHBOURS9) {
				int x = c + o;
				ok &= l.passable[x] && !l.avoid[x] && l.heaps.get(x) == null && l.plants.get(x) == null && l.traps.get(x) == null && l.getTransition(x) == null;
			}
			if (ok) best = c;
		}
		return best;
	}

	private void ankhs(Room room, Hero ha, Hero hb, NetCheck.Client a, String had) throws Exception {
		Ankh blessed = new Ankh();
		blessed.bless();
		int f = a.floors;
		room.withHero(ha, () -> {
			blessed.collect();
			ha.damage(5000, new Gold());
		});
		until(40, () -> false);
		boolean first = ha.isAlive() && a.floors == f && ha.belongings.getItem(Ankh.class) == null;

		room.withHero(hb, () -> hb.pos = away(room, ha.pos));
		room.withHero(ha, () -> {
			ha.buff(Invulnerability.class).detach(); // the blessing's
			new Ankh().collect();
			ha.damage(5000, new Gold());
		});
		boolean asked = until(100, () -> a.question != null);
		// Lying there while the window is open, with enemies and effects about, changes nothing.
		until(600, () -> false);
		boolean waits = a.question != null && !ha.isAlive() && a.floors == f;
		List<String> choices = a.question == null ? List.of() : a.question.choices();
		// Swap the armour for the potions, then go on.
		if (choices.size() >= 3) {
			a.answer(1);
			until(100, () -> a.question != null && a.question.kind() == Messages.Question.KIND_ITEM);
			a.answer(a.known.id(a.item(PotionOfHealing.class)));
			until(100, () -> a.question != null && a.question.kind() == Messages.Question.KIND_BUTTON);
			a.answer(choices.size() - 1);
		}
		boolean up = until(200, () -> a.floors > f && ha.isAlive());
		until(20, () -> false);
		boolean[] kept = {false};
		room.withHero(ha, () -> kept[0] = ha.belongings.weapon() != null && ha.belongings.armor() == null && ha.belongings.getItem(PotionOfHealing.class) != null);
		check.check("an ankh works: a blessed one at once, another after asking what to keep", first && asked && waits && up && kept[0] && differs() == null,
				"blessed " + first + ", asked " + asked + " " + choices + ", waits " + waits + ", up " + up + ", kept what was chosen " + kept[0] + ", " + differs());
		int at = pack(room.level());
		room.withHero(ha, () -> ha.pos = at);
		until(20, () -> false);
		if (at >= 0 && room.level().heaps.get(at) != null) a.send(new Messages.Act(at % room.level().width(), at / room.level().width()));
		until(400, () -> ha.buff(LostInventory.class) == null);
		until(20, () -> false);
		if (!carries(room, ha).equals(had)) check.check("the ankh's backpack gives everything back", false, "had " + had + ", has " + carries(room, ha));
	}

	/** A boss rebuilds the floor around a hero lying there; the ankh still gets them up onto open ground. */
	private void walledAnkh(Room room, Hero ha, Hero hb, NetCheck.Client a, String had) throws Exception {
		room.withHero(hb, () -> hb.pos = away(room, ha.pos));
		room.withHero(ha, () -> {
			new Ankh().collect();
			ha.damage(5000, new Gold());
		});
		boolean asked = until(100, () -> a.question != null);
		until(40, () -> false); // let the body settle where it fell
		int fell = ha.pos;
		// The floor rebuilds itself around the body, as a boss phase does, and the way in seals.
		room.withGlobals(() -> {
			room.level().passable[fell] = false;
			room.level().locked = true;
		});
		// Resting is skipped for the dying, so the body stays in the rock while the window is open.
		boolean stayed = true;
		for (int i = 0; i < 6; i++) {
			until(20, () -> false);
			stayed &= ha.pos == fell;
		}
		List<String> choices = a.question == null ? List.of() : a.question.choices();
		// Swap the armour for a potion, then go on.
		if (choices.size() >= 3) {
			a.answer(1);
			until(100, () -> a.question != null && a.question.kind() == Messages.Question.KIND_ITEM);
			a.answer(a.known.id(a.item(PotionOfHealing.class)));
			until(100, () -> a.question != null && a.question.kind() == Messages.Question.KIND_BUTTON);
			a.answer(choices.size() - 1);
		}
		boolean up = until(200, () -> ha.isAlive());
		boolean[] stood = {false};
		room.withGlobals(() -> stood[0] = room.level().passable[ha.pos] && Actor.findChar(ha.pos) == ha);
		// Put the floor back, and take the backpack that fell with them, so later phases are undisturbed.
		room.withGlobals(() -> {
			room.level().passable[fell] = true;
			room.level().locked = false;
		});
		until(20, () -> false);
		int at = pack(room.level());
		if (at >= 0) room.withHero(ha, () -> ha.pos = at);
		until(20, () -> false);
		if (at >= 0 && room.level().heaps.get(at) != null) a.send(new Messages.Act(at % room.level().width(), at / room.level().width()));
		until(400, () -> ha.buff(LostInventory.class) == null);
		until(20, () -> false);
		check.check("an ankh on a sealed floor gets the hero up out of the rock a boss built around them",
				asked && stayed && up && stood[0] && carries(room, ha).equals(had) && differs() == null,
				"asked " + asked + ", stayed " + stayed + ", up " + up + ", stands on open floor " + stood[0] + ", has " + carries(room, ha) + ", " + differs());
	}

	/** The Tengu's cell slams its door the moment the first hero steps inside, sealing the floor
	 *  while a friend is still walking up the hallway behind them. Held at the door, the second
	 *  hero gets inside first, and only then does the floor seal and the Tengu arrive -- the way
	 *  a single-player run has always gone. */
	private void tenguDoor(Room room, Hero ha, Hero hb, NetCheck.Client a, NetCheck.Client b) throws Exception {
		move(a, ha, 10);
		move(b, hb, 10);
		Room r = room(ha.id());
		Level l = r.level();
		int w = l.width();
		// Two open cells inside the Tengu's cell, below the door's row, and none on its own mark.
		List<Integer> spots = new ArrayList<>();
		for (int y = 24; y < l.height(); y++) {
			for (int x = 6; x <= 15; x++) {
				int c = x + y * w;
				if (c != 10 + 27 * w && l.passable[c] && Actor.findChar(c) == null) spots.add(c);
			}
		}
		final int cellA = spots.get(0), cellB = spots.get(1);
		// The first hero steps inside: the door must hold while the friend is still in the hallway.
		r.withHero(ha, () -> {
			ha.pos = cellA;
			l.occupyCell(ha);
		});
		until(20, () -> false);
		boolean held = ((PrisonBossLevel) l).state() == PrisonBossLevel.State.START
				&& !l.locked && hb.pos / w <= 23 && Actor.findChar(cellA) == ha;
		// The friend steps inside too: now the floor seals and the Tengu arrives, as always.
		r.withHero(hb, () -> {
			hb.pos = cellB;
			l.occupyCell(hb);
		});
		boolean started = ((PrisonBossLevel) l).state() == PrisonBossLevel.State.FIGHT_START && l.locked;
		boolean tengu = false;
		for (Mob m : l.mobs) {
			if (m instanceof Tengu) tengu = true;
		}
		// Take the fight apart again before a single beat lets the Tengu act, and send the heroes home.
		r.withHero(hb, l::unseal);
		r.withGlobals(() -> {
			for (Mob m : new ArrayList<>(l.mobs)) {
				if (m instanceof Tengu) {
					Actor.remove(m);
					l.mobs.remove(m);
				}
			}
		});
		move(a, ha, 1);
		move(b, hb, 1);
		check.check("the tengu's door holds while a friend is still outside, then seals for the fight",
				held && started && tengu && differs() == null,
				"held " + held + ", started " + started + ", tengu " + tengu + ", " + differs());
	}

	/** The host program ends and starts again, with the heroes on two floors. */
	private void saves(Room room, Hero ha, Hero hb, NetCheck.Client a, NetCheck.Client b) throws Exception {
		send(room, hb, 3);
		until(200, () -> b.snapshot.depth() == 3);
		until(100, () -> false);
		Room third = room(hb.id());
		String annHad = carries(room, ha), bobHad = carries(third, hb);
		int annHp = ha.HP, bobPos = hb.pos;
		leave(a);
		until(5, () -> false);
		String one = look(room), three = look(third);
		int bobHp = hb.HP;
		float clock = third.clock();
		int annId = ha.id();
		b.conn.close(1000, "");
		clients.clear();
		server.close();
		String summary = RunSave.summary(SAVE);
		server = open(true);
		Room r1 = null, r3 = null;
		for (Room r : server.lobby().rooms()) if (r.depth() == 1) r1 = r; else if (r.depth() == 3) r3 = r;
		boolean floors = r1 != null && r3 != null && look(r1).equals(one) && look(r3).equals(three);
		check.check("a run outlives the host program", floors && summary != null && summary.contains("Ann".toLowerCase()) && summary.contains("floor 3"),
				summary + (floors ? "" : "\nwas " + one + "\nis  " + (r1 == null ? null : look(r1)) + "\nwas " + three + "\nis  " + (r3 == null ? null : look(r3))));

		NetCheck.Client a2 = join("ann", "WARRIOR"), b2 = join("bob", "MAGE");
		Hero na = hero(a2), nb = hero(b2);
		Room ra = room(na.id()), rb = room(nb.id());
		boolean same = ra == r1 && rb == r3 && na.id() == annId && carries(ra, na).equals(annHad) && carries(rb, nb).equals(bobHad) && Math.abs(na.HP - annHp) <= 2
				&& Math.abs(nb.HP - bobHp) <= 2 && rb.level().distance(nb.pos, bobPos) <= 1;
		check.check("everyone gets the hero they had", same && differs() == null, same ? "" + differs() : "ann had " + annHad + ", has " + carries(ra, na) + "; bob had " + bobHad + ", has " + carries(rb, nb));
		float began = rb.clock();
		until(400, () -> false);
		check.check("a floor from a save runs on from its own time", Math.abs(began - clock) < 3 && rb.clock() > began + 9 && rb.spins() == 0 && server.failures() == 0 && differs() == null,
				String.format("saved at %.1f, went on at %.1f, now %.1f, %s", clock, began, rb.clock(), differs()));

		lost(ra, na, a2, b2, nb);
	}

	/** Easy keeps everything; a boss floor gives no returns; and when nobody is left the run is over. */
	private void lost(Room ra, Hero ha, NetCheck.Client ann, NetCheck.Client b, Hero hb) throws Exception {
		Settings.difficulty(Difficulty.EASY);
		Room rb = room(hb.id());
		String had = carries(rb, hb);
		int f = b.floors;
		rb.withHero(hb, () -> hb.damage(5000, new Gold()));
		boolean up = until(500, () -> b.floors > f);
		until(20, () -> false);
		check.check("on easy a hero gets up with everything", up && carries(rb, hb).equals(had) && hb.buff(LostInventory.class) == null, "had " + had + ", has " + carries(rb, hb));
		Settings.difficulty(Difficulty.NORMAL);

		send(rb, hb, 5);
		until(200, () -> b.snapshot.depth() == 5);
		b.respawn = -1;
		Room boss = room(hb.id());
		boss.withHero(hb, () -> hb.damage(5000, new Gold()));
		until(40, () -> false);
		boolean none = b.respawn == 0;
		boolean on = !until(500, () -> b.snapshot.depth() == 1);
		boolean saved = Files.exists(SAVE);
		check.check("nobody gets up alone on a boss floor, and the run goes on while a friend lives", none && on && !hb.isAlive() && saved, "");

		leave(ann);
		until(500, () -> false);
		boolean waits = Files.exists(SAVE) && b.snapshot.depth() == 5 && !hb.isAlive();
		String thief = stranger("Ann");
		NetCheck.Client a = join("Ann", "WARRIOR");
		check.check("a saved run still knows whose hero is whose", thief != null && thief.contains("belongs to another"), thief);
		check.check("the run waits for a player who left with a living hero", waits && hero(a) == ha && ha.isAlive(), "");

		ra.withHero(ha, () -> ha.damage(5000, new Gold()));
		until(20, () -> false);
		boolean deleted = !Files.exists(SAVE);
		boolean anew = until(500, () -> a.snapshot.depth() == 1 && b.snapshot.depth() == 1 && a.own.isAlive() && b.own.isAlive());
		until(40, () -> false);
		Lobby.Slot slot = server.lobby().slots().get(0);
		check.check("when everyone has fallen the run is lost and a new one starts", deleted && anew && server.lobby().roomCount() == 1 && slot.size() == 2 && !slot.heroes().contains(ha)
				&& slot.heroes().get(0).lvl == 1 && Files.exists(SAVE) && server.failures() == 0, "deleted " + deleted + ", anew " + anew + ", " + server.lobby().roomCount() + " floors");

		check.check("a new run's first floor is stocked for everyone who starts it", slot.room().stockedFor() == 2, "for " + slot.room().stockedFor());

		// A file that is no save is refused, and left alone.
		for (NetCheck.Client c : clients) c.conn.close(1000, "");
		clients.clear();
		server.close();
		byte[] good = Files.readAllBytes(SAVE);
		Files.write(SAVE, java.util.Arrays.copyOf(good, good.length / 2));
		String why = null;
		try {
			open(true).close();
		} catch (IOException e) {
			why = String.valueOf(e.getMessage());
		}
		check.check("a damaged save is refused and not written over", why != null && Files.size(SAVE) == good.length / 2, why);
		server = open(false);
	}

	// ---- helpers ----

	/** Someone else, who knows the name but not the secret. Returns why they were turned away. */
	private String stranger(String name) throws Exception {
		NetCheck.Client c = new NetCheck.Client(server.port(), name, "", Protocol.VERSION, "ROGUE", "guessed");
		clients.add(c);
		until(200, () -> c.refused != null || c.welcome != null);
		clients.remove(c);
		c.conn.close(1000, "");
		return c.refused;
	}

	static void send(Room from, Hero h, int depth) {
		from.withHero(h, () -> {
			InterlevelScene.mode = InterlevelScene.Mode.RETURN;
			InterlevelScene.returnDepth = depth;
			InterlevelScene.returnBranch = 0;
			InterlevelScene.returnPos = -1;
			Game.switchScene(InterlevelScene.class);
		});
	}

	private static int count(boolean[] b) {
		int n = 0;
		for (boolean x : b) if (x) n++;
		return n;
	}

	private static int pack(Level l) {
		for (Heap h : l.heaps.valueList()) if (h.items.stream().anyMatch(i -> i instanceof LostBackpack)) return h.pos;
		return -1;
	}

	/** A cell at least five steps away with nobody on it. */
	private static int away(Room room, int from) {
		Level l = room.level();
		PathFinder.buildDistanceMap(from, l.passable);
		for (int c = 0; c < l.length(); c++) {
			if (PathFinder.distance[c] != Integer.MAX_VALUE && PathFinder.distance[c] > 5 && !l.avoid[c] && l.heaps.get(c) == null && l.getTransition(c) == null && Actor.findChar(c) == null) return c;
		}
		throw new IllegalStateException("nowhere to go");
	}

	/** Whether the hero still holds all that this line lists. Looks past a lost backpack, which hides things. */
	private static boolean had(Hero h, String line) { return line.startsWith(NetCheck.list(h).toString()); }

	private static String carries(Room room, Hero h) {
		String[] out = {null};
		room.withHero(h, () -> {
			List<String> slots = new ArrayList<>();
			for (int i = 0; i < 4; i++) slots.add(Dungeon.quickslot.getItem(i) == null ? "-" : Dungeon.quickslot.getItem(i).getClass().getSimpleName());
			out[0] = NetCheck.list(h) + ", " + Dungeon.gold + " gold, slots " + slots + ", level " + h.lvl;
		});
		return out[0];
	}

	/** Everything about a floor that a save must bring back, with how long each creature still waits. */
	private static String look(Room room) {
		Map<String, Object> out = new TreeMap<>(FloorCheck.floor(room.level()));
		room.withGlobals(() -> {
			Map<Integer, String> mobs = new TreeMap<>();
			for (Mob m : room.level().mobs) {
				List<String> buffs = new ArrayList<>();
				for (Buff x : m.buffs()) buffs.add(x.getClass().getSimpleName());
				buffs.sort(null);
				mobs.put(m.id(), m.getClass().getSimpleName() + " at " + m.pos + " HP " + m.HP + " waits " + Math.round(10 * (((RtActor) (Char) m).spdcoop$rtTime() - Actor.now())) + " " + buffs);
			}
			out.put("creatures", mobs);
		});
		return out.toString();
	}

	/** What any window has wrong, or null. */
	String differs() throws InterruptedException {
		String d = null;
		for (int i = 0; i < 100; i++) {
			d = null;
			for (NetCheck.Client c : clients) {
				c.read();
				Room r = room(c.welcome.heroId());
				if (d == null) d = FloorCheck.compare(r, c);
				Map<Integer, String> host = new TreeMap<>(), window = new TreeMap<>();
				int w = r.level().width();
				List<Char> all = new ArrayList<>(r.heroes());
				all.addAll(r.level().mobs);
				for (Char x : all) host.put(x.id(), x.pos + " hp " + x.HP);
				c.world.forEach((id, v) -> window.put(id, (v[0] + v[1] * w) + " hp " + v[2]));
				if (d == null && !host.equals(window)) d = "host " + host + ", window " + window;
			}
			if (d == null) return null;
			Thread.sleep(5);
		}
		return d;
	}
}
