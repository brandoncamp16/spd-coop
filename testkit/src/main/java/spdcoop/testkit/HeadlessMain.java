package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Gauntlet;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Glaive;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Scimitar;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.watabou.utils.PathFinder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import spdcoop.api.AttackMode;
import spdcoop.api.Balance;
import spdcoop.api.Difficulty;
import spdcoop.realtime.Combat;
import spdcoop.realtime.HeroInput;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.Settings;
import spdcoop.server.Room;
import spdcoop.server.Server;
import spdcoop.server.Stands;
import spdcoop.server.headless.Stage;
import spdcoop.testkit.mixin.ActorAccess;

/** Plays the game's own rules without a window. Exits with an error if any check fails. */
public final class HeadlessMain {
	private static final String ONLY = System.getProperty("spdcoop.only");
	private static int failures, parts;

	private HeadlessMain() {}

	public static void main(String[] args) {
		// Loads every class any mod patches, so a patch that no longer fits fails here.
		MixinEnvironment.getCurrentEnvironment().audit();
		check("every patch applies", true, "");
		Balance b = Balance.get();
		check("balance numbers load", b.heroStep() > 0 && b.enemyAttack(Difficulty.EASY) == 3 * b.enemyAttack(Difficulty.NORMAL) && b.enemyWindup() > 0,
				"hero step " + b.heroStep() + " s, enemy attack " + b.enemyAttack(Difficulty.NORMAL) + " s");
		Stage.boot();
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		// Each part stands alone: -Ponly=net runs just that one. Without it everything runs, in this order.
		part("rules", () -> {
			floors();
			turns(Integer.getInteger("spdcoop.runs", 100));
			realTime(Integer.getInteger("spdcoop.rooms", 20));
			serverRooms(2);
			roomInput();
			joinCrowded();
			quietStart();
			ownEyes();
			LootCheck.run(HeadlessMain::check);
		});
		part("net", () -> NetCheck.run(HeadlessMain::check));
		part("floor", () -> FloorCheck.run(HeadlessMain::check));
		part("choices", () -> ChoiceCheck.run(HeadlessMain::check));
		part("end", () -> EndCheck.run(HeadlessMain::check));
		part("console", () -> ConsoleCheck.run(HeadlessMain::check));
		part("wait", () -> WaitCheck.run(HeadlessMain::check));
		part("stairs", () -> StairsCheck.run(HeadlessMain::check));
		part("quest", () -> QuestCheck.run(HeadlessMain::check));
		part("fall", () -> FallCheck.run(HeadlessMain::check, FallCheck::play));
		part("boss", () -> FallCheck.run(HeadlessMain::check, BossCheck::doors));
		part("bosses", () -> FallCheck.run(HeadlessMain::check, BossCheck::others));
		part("scaling", () -> FallCheck.run(HeadlessMain::check, ScaleCheck::play));
		part("public", () -> FallCheck.run(HeadlessMain::check, PublicCheck::play));
		part("split", () -> SplitCheck.run(HeadlessMain::check));
		part("alone", () -> AloneCheck.run(HeadlessMain::check));
		part("gear", () -> FallCheck.run(HeadlessMain::check, FallCheck::mage));
		part("solo", () -> {
			DropCheck.run(HeadlessMain::check, () -> room(77, 2, 1, 1000).get(0));
			weapons();
			TurnCheck.run(HeadlessMain::check, depth -> room(6100 + depth, depth, 1, 500).get(0));
			ShotCheck.run(HeadlessMain::check, depth -> room(6100 + depth, depth, 1, 500).get(0));
			PaceCheck.run(HeadlessMain::check, depth -> room(6100 + depth, depth, 1, 500).get(0));
			QolCheck.run(HeadlessMain::check, depth -> room(6100 + depth, depth, 1, 500).get(0));
			EffectCheck.run(HeadlessMain::check, depth -> room(6300 + depth, depth, 1, 500).get(0));
		});
		part("engine", () -> {
			engine();
			ShopkeeperCheck.run(HeadlessMain::check, HeadlessMain::shopFloor, RealTime::tick);
			RealTime.start(false);
		});
		part("tutorial", () -> TutorialCheck.run(HeadlessMain::check));
		part("coop", () -> CoopCheck.run(HeadlessMain::check));
		part("without", () -> WithoutCheck.run(HeadlessMain::check));
		part("sdl", () -> SdlCheck.run(HeadlessMain::check));
		if (parts == 0) check("there is a part called " + ONLY, false, "");
		String what = ONLY == null ? "HEADLESS" : ONLY.toUpperCase(java.util.Locale.ROOT);
		System.out.println(what + (failures == 0 ? " CHECK PASSED" : " CHECK FAILED: " + failures));
		System.exit(failures == 0 ? 0 : 1);
	}

	private static void part(String name, Runnable checks) {
		if (ONLY != null && !ONLY.equals(name)) return;
		parts++;
		checks.run();
	}

	private static void check(String name, boolean ok, String detail) {
		if (!ok) failures++;
		System.out.printf("%-4s %s%s%n", ok ? "ok" : "FAIL", name, detail == null || detail.isEmpty() ? "" : " (" + detail + ")");
	}

	private static void floors() {
		Dungeon.seed = 12345;
		Dungeon.init();
		int made = 0;
		Map<String, Integer> errors = new TreeMap<>();
		for (int depth = 1; depth <= 26; depth++) {
			Dungeon.depth = depth;
			Dungeon.branch = 0;
			try {
				Dungeon.newLevel();
				made++;
			} catch (RuntimeException e) {
				note(errors, e);
			}
		}
		check("all 26 floors generate", made == 26, made + " made" + show(errors));
	}

	/** Two heroes take normal turns on one floor and fight what they see. */
	private static void turns(int runs) {
		int finished = 0;
		Map<String, Integer> errors = new TreeMap<>();
		for (int r = 0; r < runs; r++) {
			try {
				List<Hero> heroes = room(1000 + r, 1 + r % 4, 2, 200);
				for (int i = 0; i < 4000 && heroes.stream().allMatch(Hero::isAlive); i++) {
					Actor next = earliest(Float.MAX_VALUE);
					if (next == null) break;
					if (act(next, heroes) && next instanceof Hero h && h.curAction == null) fightOrRest(h);
				}
				finished++;
			} catch (RuntimeException e) {
				note(errors, e);
			}
		}
		check("two heroes share turn-based floors", finished == runs, finished + "/" + runs + show(errors));
	}

	private static void fightOrRest(Hero h) {
		Level level = Dungeon.level;
		Mob near = null;
		for (Mob m : level.mobs) {
			if (m.isAlive() && m.alignment == Char.Alignment.ENEMY && level.heroFOV[m.pos]
					&& (near == null || level.distance(h.pos, m.pos) < level.distance(h.pos, near.pos))) near = m;
		}
		if (near != null && level.adjacent(h.pos, near.pos)) h.curAction = new HeroAction.Attack(near);
		else h.rest(false);
	}

	/** Five idle heroes on one floor for a minute of 40-steps-a-second time. */
	private static void realTime(int rooms) {
		int finished = 0;
		Map<String, Integer> errors = new TreeMap<>();
		for (int r = 0; r < rooms; r++) {
			try {
				List<Hero> heroes = room(5000 + r, 2 + r % 3, 5, 500);
				for (int tick = 1; tick <= 40 * 60; tick++) step(tick / 40f, heroes);
				finished++;
			} catch (RuntimeException e) {
				note(errors, e);
			}
		}
		check("five heroes share real-time floors", finished == rooms, finished + "/" + rooms + show(errors));
	}

	/** What a room's stand-ins recorded, busiest first, so a failure says what really happened. */
	private static String kinds(Stands.Recording r) {
		Map<String, Integer> n = new TreeMap<>();
		for (String e : r.events()) n.merge(e, 1, Integer::sum);
		List<String> seen = new ArrayList<>();
		for (Map.Entry<String, Integer> e : n.entrySet()) seen.add(e.getValue() + " " + e.getKey());
		seen.sort((x, y) -> Integer.compare(Integer.parseInt(y.split(" ", 2)[0]), Integer.parseInt(x.split(" ", 2)[0])));
		return seen.isEmpty() ? "nothing recorded" : String.join(", ", seen);
	}

	/**
	 * Two rooms in one game, live at the same time and stepped in turn: the server runtime's own
	 * check, that swapping the game's statics in and out leaves every floor with its own actors,
	 * its own clock and its own fighting. {@link #realTime} runs one floor at a time instead.
	 */
	private static void serverRooms(int runs) {
		int distinct = 0, fought = 0, followed = 0, stuck = 0;
		String tally = "nothing ran";
		Map<String, Integer> errors = new TreeMap<>();
		for (int r = 0; r < runs; r++) {
			try {
				Stands.Recording first = new Stands.Recording();
				Stands.Recording second = new Stands.Recording();
				Server server = new Server();
				server.start(7000 + r);
				Room a = server.open(1 + r, 0, HeroClass.WARRIOR, first);
				Room b = server.open(3 + r, 0, HeroClass.MAGE, second);
				for (Room room : server.rooms()) {
					for (Hero h : room.heroes()) h.HP = h.HT = 500;
					for (Mob m : room.level().mobs) if (m.alignment == Char.Alignment.ENEMY) m.beckon(room.hero().pos);
				}
				for (int tick = 1; tick <= 40 * 20; tick++) {
					if (tick % 8 == 0) {
						// A stand-in for the players: walk at whatever is closest and swing.
						for (Room room : server.rooms()) {
							room.withGlobals(() -> {
								for (Hero h : room.heroes()) {
									if (h.isAlive() && h.ready && h.curAction == null) seek(h);
								}
							});
						}
					}
					server.step();
				}
				distinct += a.level() != b.level() && a.depth() != b.depth() ? 1 : 0;
				// What the last run produced, so a failure says which half came up empty.
				tally = a.actions() + "+" + b.actions() + " turns; "
						+ kinds(first) + " | " + kinds(second);
				fought += a.actions() > 0 && b.actions() > 0
						&& first.count("attack") > 0 && second.count("attack") > 0 ? 1 : 0;
				followed += b.heroes().contains(Dungeon.hero) ? 1 : 0;
				stuck += a.spins() + b.spins();
			} catch (RuntimeException e) {
				note(errors, e);
			}
		}
		check("two rooms in one game are different floors", distinct == runs, distinct + "/" + runs + show(errors));
		check("both rooms fought and got their turns", fought == runs, fought + "/" + runs + " last run: " + tally + show(errors));
		check("the hero the game switches to follows the room being stepped", followed == runs, followed + "/" + runs);
		check("no actor in a room was pushed out for spinning", stuck == 0, stuck + " pushed out");
	}

	/** Two players in one room: each has their own attack mode and held button. */
	private static void roomInput() {
		Server server = new Server();
		server.start(4242);
		Room room = server.open(1, 0, HeroClass.WARRIOR, new Stands.Recording());
		room.addHero(HeroClass.WARRIOR);
		Hero[] h = room.heroes().toArray(new Hero[0]);
		Rat[] rat = new Rat[2];
		room.withGlobals(() -> {
			for (Mob m : new ArrayList<>(room.level().mobs)) Actor.remove(m);
			room.level().mobs.clear();
			for (int i = 0; i < 2; i++) {
				h[i].HP = h[i].HT = 100_000;
				h[i].STR = 20;
				h[i].belongings.weapon = new Dagger();
				for (int o : PathFinder.NEIGHBOURS8) {
					int cell = h[i].pos + o;
					if (!room.level().passable[cell] || Actor.findChar(cell) != null) continue;
					rat[i] = new Rat();
					rat[i].HP = rat[i].HT = 100_000;
					rat[i].pos = cell;
					room.level().mobs.add(rat[i]);
					Stage.dress(rat[i]);
					Actor.add(rat[i]);
					break;
				}
			}
		});
		if (rat[0] == null || rat[1] == null) {
			check("each player in a room has their own controls", false, "no room for a rat beside each hero");
			return;
		}
		HeroInput first = ((RtHero) h[0]).spdcoop$input(), second = ((RtHero) h[1]).spdcoop$input();
		first.mode = AttackMode.MANUAL;
		second.mode = AttackMode.MANUAL;
		int[] off = swings(server, h);
		second.held = true;
		int[] held = swings(server, h);
		second.held = false;
		first.mode = AttackMode.AUTO;
		room.withHero(h[0], () -> { if (h[0].handle(rat[0].pos)) h[0].next(); }); // Auto carries on a fight the player starts
		int[] auto = swings(server, h);
		check("each player in a room has their own controls",
				off[0] == 0 && off[1] == 0 && held[0] == 0 && held[1] >= 9 && auto[0] >= 9 && auto[1] <= 1,
				"swings in 10 s: both on Manual " + off[0] + "/" + off[1] + ", second holds attack " + held[0] + "/" + held[1]
						+ ", first on Auto " + auto[0] + "/" + auto[1]);
	}

	/** Players join one who has no free cell beside them: each must still get a cell of their own. */
	private static void joinCrowded() {
		Server server = new Server();
		server.start(4242);
		Room room = server.open(1, 0, HeroClass.WARRIOR, new Stands.Recording());
		int around = 0;
		for (int o : PathFinder.NEIGHBOURS8) if (room.level().passable[room.hero().pos + o]) around++;
		for (int i = 0; i < around + 3; i++) room.addHero(HeroClass.MAGE);
		long cells = room.heroes().stream().mapToInt(h -> h.pos).distinct().count();
		boolean open = room.heroes().stream().allMatch(h -> room.level().passable[h.pos]);
		check("players joining a crowded spot get cells of their own", cells == around + 4 && open,
				(around + 4) + " heroes on " + cells + " cells");
	}

	/** A new floor's enemies are asleep until something wakes them, as in solo play. */
	private static void quietStart() {
		int all = 0, asleep = 0, close = 0;
		for (int seed = 0; seed < 10; seed++) {
			Server server = new Server();
			server.start(5000 + seed);
			Room room = server.open(1, 0, HeroClass.WARRIOR, new Stands.Recording());
			for (int i = 0; i < 40 * 10; i++) server.step();
			for (Mob m : room.level().mobs) {
				if (m.alignment != Char.Alignment.ENEMY) continue;
				all++;
				if (m.state == m.SLEEPING || m.state == m.PASSIVE) asleep++;
				if (m.state == m.HUNTING) close++;
			}
		}
		check("enemies sleep until something wakes them", asleep >= all * 0.8f && close <= all * 0.1f,
				"after 10 s, " + asleep + " of " + all + " asleep, " + close + " hunting");
	}

	/** Two heroes far apart: each sees the cells around them and not the ones around the other. */
	private static void ownEyes() {
		Server server = new Server();
		server.start(4242);
		Room room = server.open(1, 0, HeroClass.WARRIOR, new Stands.Recording());
		Hero a = room.hero(), b = room.addHero(HeroClass.MAGE);
		room.withGlobals(() -> {
			for (Mob m : new ArrayList<>(room.level().mobs)) Actor.remove(m);
			room.level().mobs.clear();
			b.pos = farCell(room.level(), a.pos, 40);
		});
		boolean ok = true;
		for (int i = 0; i < 80; i++) {
			server.step();
			// The first second lets both of them look around once.
			if (i >= 40) ok &= a.fieldOfView[a.pos] && b.fieldOfView[b.pos] && !a.fieldOfView[b.pos] && !b.fieldOfView[a.pos];
		}
		check("each player in a room sees with their own eyes", ok, "cells " + a.pos + " and " + b.pos);
	}

	/** Runs ten seconds and returns how often each hero swung in them. */
	private static int[] swings(Server server, Hero[] h) {
		int[] n = new int[2];
		float[] last = {cooldown(h[0]), cooldown(h[1])};
		for (int tick = 0; tick < 400; tick++) {
			server.step();
			for (int i = 0; i < 2; i++) {
				// Every swing restarts the weapon's cooldown.
				if (cooldown(h[i]) != last[i]) n[i]++;
				last[i] = cooldown(h[i]);
			}
		}
		return n;
	}

	private static float cooldown(Hero h) { return ((RtHero) h).spdcoop$weapon().readyAt(); }

	private static void weapons() {
		for (MeleeWeapon w : new MeleeWeapon[] {new Dagger(), new Scimitar(), new Gauntlet(), new Glaive()}) {
			w.identify();
			List<Hero> heroes = room(4242, 1, 1, 100_000);
			Level level = Dungeon.level;
			Hero hero = heroes.get(0);
			for (Mob m : new ArrayList<>(level.mobs)) Actor.remove(m);
			level.mobs.clear();
			hero.STR = 20;
			hero.belongings.weapon = w;
			Rat rat = new Rat();
			rat.HP = rat.HT = 100_000;
			for (int o : PathFinder.NEIGHBOURS8) {
				if (level.passable[hero.pos + o]) {
					rat.pos = hero.pos + o;
					break;
				}
			}
			level.mobs.add(rat);
			Stage.dress(rat);
			Actor.add(rat);
			for (int tick = 1; tick <= 40 * 30; tick++) {
				if (hero.curAction == null) hero.curAction = new HeroAction.Attack(rat);
				step(tick / 40f, heroes);
			}
			int swings = Stage.attacks(hero);
			float want = 30 / w.delayFactor(hero);
			check(w.getClass().getSimpleName() + " keeps its speed in real time", Math.abs(swings - want) <= 1.5f,
					swings + " swings in 30 s, expected about " + Math.round(want));
		}
	}

	// ---- the real-time engine itself (one hero, the way a player plays) ----

	private static void engine() {
		Settings.attackMode(AttackMode.AUTO);
		for (MeleeWeapon w : new MeleeWeapon[] {new Dagger(), new Scimitar(), new Gauntlet(), new Glaive()}) {
			Rat rat = arena(w);
			Hero hero = Dungeon.hero;
			run(0.1f);
			if (hero.handle(rat.pos)) hero.next(); // the first punch is the player's
			run(30);
			int swings = Stage.attacks(hero);
			float want = 30 / Combat.heroWeaponDelay(hero, hero.attackDelay()) + 1;
			check(w.getClass().getSimpleName() + " keeps swinging in Auto once the player has struck", Math.abs(swings - want) <= 1.5f,
					swings + " swings in 30 s, expected about " + Math.round(want));
			if (w instanceof Dagger) {
				int bites = Stage.attacks(rat);
				check("a rat bites after 1 s, then as often as the hero swings", Math.abs(bites - 30) <= 2, bites + " bites in 30 s, expected about 30");
			}
		}

		Settings.attackMode(AttackMode.MANUAL);
		arena(new Dagger());
		run(10);
		int idle = Stage.attacks(Dungeon.hero);
		Combat.held = true;
		run(10);
		Combat.held = false;
		int heldSwings = Stage.attacks(Dungeon.hero) - idle;
		check("Manual does nothing until attack is pressed", idle == 0, idle + " swings without a press");
		check("Manual keeps swinging while attack is held", heldSwings >= 9, heldSwings + " swings in 10 s held");

		Settings.attackMode(AttackMode.AUTO);

		difficultyPerGame();
		enemySpeeds(Difficulty.EASY, 3);
		enemySpeeds(Difficulty.NORMAL, 1);
		walking();
		counters();
		itemTime();
		controls();
		bots(Integer.getInteger("spdcoop.bots", 10));
		deepBots(Integer.getInteger("spdcoop.deep", 2));
		RealTime.start(false);
	}

	/** One hero beside a rat that cannot die. */
	private static Rat arena(MeleeWeapon w) {
		w.identify();
		List<Hero> heroes = room(4242, 1, 1, 100_000);
		Level level = Dungeon.level;
		Hero hero = heroes.get(0);
		for (Mob m : new ArrayList<>(level.mobs)) Actor.remove(m);
		level.mobs.clear();
		hero.STR = 20;
		hero.belongings.weapon = w;
		Rat rat = new Rat();
		rat.HP = rat.HT = 100_000;
		for (int o : PathFinder.NEIGHBOURS4) {
			if (level.passable[hero.pos + o] && level.findMob(hero.pos + o) == null) {
				rat.pos = hero.pos + o;
				break;
			}
		}
		level.mobs.add(rat);
		Stage.dress(rat);
		Actor.add(rat);
		rat.aggro(hero);
		RealTime.start(true);
		return rat;
	}

	/** A quiet floor with one sturdy hero, for the shopkeeper checks. */
	private static Hero shopFloor(int depth) {
		Hero hero = room(4200 + depth, depth, 1, 100_000).get(0);
		Settings.attackMode(AttackMode.MANUAL);
		RealTime.start(true);
		return hero;
	}

	/** Runs for this many seconds of rule time, which is one per turn also when turns are quicker. */
	private static void run(float seconds) {
		float start = RealTime.world();
		for (int i = 0, n = Math.round(seconds / RealTime.DT); i < n && RealTime.world() - start < seconds; i++) RealTime.tick();
	}

	/** The choice on the hero screen belongs to the game it starts, not to the others. */
	private static void difficultyPerGame() {
		int slot = GamesInProgress.curSlot;
		GamesInProgress.curSlot = 1;
		Settings.chooseDifficulty(Difficulty.EASY);
		Dungeon.init();
		GamesInProgress.curSlot = 2;
		Settings.chooseDifficulty(Difficulty.NORMAL);
		Dungeon.init();
		Difficulty second = Settings.difficulty();
		GamesInProgress.curSlot = 1;
		Difficulty first = Settings.difficulty();
		GamesInProgress.curSlot = slot;
		check("each saved game keeps its own difficulty", first == Difficulty.EASY && second == Difficulty.NORMAL, first + " and " + second);
	}

	/** Seconds per enemy turn on each difficulty; quick enemies keep their edge on both. */
	private static void enemySpeeds(Difficulty d, int turns) {
		Settings.difficulty(d);
		Settings.attackMode(AttackMode.MANUAL);
		for (Mob m : new Mob[] {new Rat(), new com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Skeleton(),
				new com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Monk()}) {
			Rat rat = arena(new Dagger());
			Hero hero = Dungeon.hero;
			Actor.remove(rat);
			Dungeon.level.mobs.remove(rat);
			m.pos = rat.pos;
			Dungeon.level.mobs.add(m);
			Stage.dress(m);
			Actor.add(m);
			m.aggro(hero);
			run(31); // the first second is the wind-up
			float want = 30 / (m.attackDelay() * turns);
			int hits = Stage.attacks(m);
			check(m.getClass().getSimpleName() + " on " + d + " attacks once per " + m.attackDelay() * turns + " s", Math.abs(hits - want) <= Math.max(1, want / 10), hits + " attacks in 30 s, expected about " + Math.round(want));
		}
		Settings.attackMode(AttackMode.AUTO);
	}

	private static void walking() {
		List<Hero> heroes = room(777, 1, 1, 100_000);
		Level level = Dungeon.level;
		Hero hero = heroes.get(0);
		for (Mob m : new ArrayList<>(level.mobs)) Actor.remove(m);
		level.mobs.clear();
		RealTime.start(true);
		run(0.1f);
		int target = seenCell(level, hero.pos, 8);
		int from = hero.pos, moves = 0, last = hero.pos;
		float start = RealTime.world(), end = start;
		if (hero.handle(target)) hero.next();
		for (int i = 0; i < 400 && hero.pos != target; i++) {
			RealTime.tick();
			if (hero.pos != last) { moves++; last = hero.pos; end = RealTime.world(); }
		}
		float perTile = moves == 0 ? 0 : (end - start) / moves;
		check("the hero walks a tile every 0.15 s", hero.pos == target && Math.abs(perTile - 0.15f) < 0.03f,
				moves + " tiles from " + from + ", " + String.format("%.3f", perTile) + " s each");
	}

	/** Every turn counter named in balance.json exists, and an Evil Eye's beam cooldown follows seconds. */
	@SuppressWarnings("unchecked")
	private static void counters() {
		List<Class<? extends Mob>> classes = new ArrayList<>();
		String[] names = {"CrystalSpire", "DM200", "DM300", "DemonSpawner", "DwarfKing", "Elemental", "Eye", "GnollGeomancer",
				"Golem", "Spinner", "Succubus", "Tengu", "YogDzewa", "YogFist", "Rat"};
		int found;
		try {
			for (String n : names) classes.add((Class<? extends Mob>) Class.forName("com.shatteredpixel.shatteredpixeldungeon.actors.mobs." + n));
			found = spdcoop.realtime.TurnCounters.checkAll(classes);
		} catch (ReflectiveOperationException | IllegalStateException e) {
			check("turn counters in balance.json exist", false, e.toString());
			return;
		}
		// 17 listed fields, plus Mob.investigatingTurns once for each of the 15 classes.
		check("turn counters in balance.json exist", found == 17 + names.length, found + " fields found");
	}

	/** The controller mod finds visible enemies and switches the real-time target through HeroControl. */
	private static void controls() {
		spdcoop.api.HeroControl control = spdcoop.api.HeroControls.get();
		check("real time installs the shared hero control", control instanceof spdcoop.realtime.SoloControl,
				String.valueOf(control));
		if (control == null) return;
		Rat first = arena(new Dagger());
		Hero hero = Dungeon.hero;
		Level level = Dungeon.level;
		for (int o : new int[] {-2, 2 * level.width()}) {
			int cell = hero.pos + o;
			if (!level.passable[cell] || level.findMob(cell) != null) continue;
			Rat r = new Rat();
			r.pos = cell;
			level.mobs.add(r);
			Stage.dress(r);
			Actor.add(r);
		}
		run(0.5f);
		List<spdcoop.api.TargetStep.Foe> foes = spdcoop.controller.Foes.all();
		int id = spdcoop.controller.logic.TargetCycle.step(foes, -1, 1);
		control.target(id);
		int next = spdcoop.controller.logic.TargetCycle.step(foes, id, 1);
		control.target(next);
		int tapped = ((spdcoop.realtime.RtHero) hero).spdcoop$tapped();
		check("controller target switching reaches the hero", foes.size() >= 2 && id == first.id() && tapped == next && next != id,
				foes.size() + " enemies seen, nearest " + id + " (rat beside the hero " + first.id() + "), then " + next + ", hero targets " + tapped);
	}

	/** Using an item takes the original's turn cost in seconds, like the online version. */
	private static void itemTime() {
		List<Hero> heroes = room(31337, 1, 1, 100);
		Level level = Dungeon.level;
		for (Mob m : new ArrayList<>(level.mobs)) Actor.remove(m);
		level.mobs.clear();
		Hero hero = heroes.get(0);
		hero.HP = 50;
		RealTime.start(true);
		run(0.5f);
		com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing p = new com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing();
		p.collect();
		float start = RealTime.real();
		p.execute(hero, com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion.AC_DRINK);
		int i = 0;
		while (i++ < 200 && !(hero.ready && ((spdcoop.realtime.RtActor) hero).spdcoop$parked())) RealTime.tick();
		float busy = RealTime.real() - start;
		check("drinking a potion keeps the hero busy about 1 s", Math.abs(busy - 1f) <= 0.1f && hero.HP > 50,
				String.format("%.2f s, HP %d", busy, hero.HP));
	}

	/** One short run on every floor, bosses included: no errors and nothing stuck. */
	private static void deepBots(int seeds) {
		int finished = 0;
		Map<String, Integer> errors = new TreeMap<>();
		int trips = RealTime.loopTrips();
		HeroClass[] classes = HeroClass.values();
		for (int s = 0; s < seeds; s++) {
			for (int depth = 1; depth <= 26; depth++) {
				// Every class gets turns, so class abilities and starting kits are exercised.
				GamesInProgress.selectedClass = classes[(s * 26 + depth) % classes.length];
				try {
					List<Hero> heroes = room(7000 + s * 100 + depth, depth, 1, 0);
					Hero hero = heroes.get(0);
					hero.HP = hero.HT = 100 + 20 * depth;
					RealTime.start(true);
					for (int i = 0; i < 40 * 45 && hero.isAlive(); i++) {
						if (i % 8 == 0 && hero.ready && hero.curAction == null) seek(hero);
						RealTime.tick();
					}
					finished++;
				} catch (RuntimeException e) {
					note(errors, e);
				}
			}
		}
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		check("bots of every class play all 26 floors in real time", finished == seeds * 26, finished + "/" + seeds * 26 + show(errors));
		check("no creature got stuck on deep floors", RealTime.loopTrips() == trips, (RealTime.loopTrips() - trips) + " loop stops");
		check("every animation the rules wait for comes to an end", RealTime.abandoned().isEmpty(), "left waiting: " + RealTime.abandoned());
	}

	/** A reachable cell about {@code steps} steps away. */
	private static int farCell(Level level, int from, int steps) { return cell(level, from, steps, level.passable); }

	/** The same, over cells the hero has seen. The game finds no paths over others. */
	private static int seenCell(Level level, int from, int steps) {
		boolean[] seen = new boolean[level.length()];
		for (int c = 0; c < seen.length; c++) seen[c] = level.passable[c] && level.visited[c];
		return cell(level, from, steps, seen);
	}

	private static int cell(Level level, int from, int steps, boolean[] over) {
		PathFinder.buildDistanceMap(from, over);
		int best = -1;
		for (int c = 0; c < level.length(); c++) {
			int d = PathFinder.distance[c];
			if (d == Integer.MAX_VALUE || level.findMob(c) != null || !level.passable[c]) continue;
			if (best == -1 || Math.abs(d - steps) < Math.abs(PathFinder.distance[best] - steps)) best = c;
		}
		return best;
	}

	/**
	 * A simple player on floors 1 to 4: walk to the nearest enemy and let Auto fight it.
	 * Floor 5 (Goo) needs boss sprite stand-ins, which come with the boss work.
	 */
	private static void bots(int seeds) {
		int finished = 0, alive = 0, kills = 0;
		Map<String, Integer> errors = new TreeMap<>();
		int trips = RealTime.loopTrips();
		for (int s = 0; s < seeds; s++) {
			for (int depth = 1; depth <= 5; depth++) {
				try {
					List<Hero> heroes = room(9000 + s * 10 + depth, depth, 1, 0);
					Hero hero = heroes.get(0);
					hero.HP = hero.HT = 60 + 10 * depth;
					RealTime.start(true);
					int before = Dungeon.level.mobs.size();
					for (int i = 0; i < 40 * 90 && hero.isAlive(); i++) {
						if (i % 8 == 0 && hero.ready && hero.curAction == null) seek(hero);
						RealTime.tick();
					}
					if (hero.isAlive()) alive++;
					kills += Math.max(0, before - Dungeon.level.mobs.size());
					finished++;
				} catch (RuntimeException e) {
					note(errors, e);
				}
			}
		}
		int runs = seeds * 5;
		check("bots play floors 1-5 in real time", finished == runs, finished + "/" + runs + ", " + alive + " survived 90 s, " + kills + " enemies gone" + show(errors));
		check("no creature got stuck acting", RealTime.loopTrips() == trips, (RealTime.loopTrips() - trips) + " loop stops");
	}

	private static void seek(Hero h) {
		Level level = Dungeon.level;
		Mob near = null;
		for (Mob m : level.mobs) {
			if (m.isAlive() && m.alignment == Char.Alignment.ENEMY && level.heroFOV[m.pos]
					&& (near == null || level.distance(h.pos, m.pos) < level.distance(h.pos, near.pos))) near = m;
		}
		if (near == null) {
			for (Mob m : level.mobs) if (m.alignment == Char.Alignment.ENEMY) m.beckon(h.pos);
			return;
		}
		// An enemy in sight is an attack whether or not it is beside us; Hero.handle() decides which,
		// and skipping the adjacent case here left the hero swinging only at whatever walked into it.
		if (h.handle(near.pos)) h.next();
	}

	private static List<Hero> room(long seed, int depth, int count, int health) {
		Actor.clear();
		Dungeon.seed = seed;
		Dungeon.init();
		Dungeon.depth = depth;
		Dungeon.branch = 0;
		Level level = Dungeon.newLevel();
		Stage.enter(level);
		List<Hero> heroes = new ArrayList<>(List.of(Dungeon.hero));
		int door = level.getTransition(null).cell();
		Dungeon.hero.pos = door;
		for (int o : PathFinder.NEIGHBOURS8) {
			if (heroes.size() == count) break;
			if (!level.passable[door + o] || level.findMob(door + o) != null) continue;
			Hero h = new Hero();
			Dungeon.hero = h;
			h.live();
			HeroClass.MAGE.initHero(h);
			h.pos = door + o;
			heroes.add(h);
		}
		Dungeon.hero = heroes.get(0);
		Actor.init();
		for (Hero h : heroes) {
			h.HP = h.HT = health;
			if (h != heroes.get(0)) Actor.add(h);
		}
		Stage.dress(level, heroes);
		for (Mob m : level.mobs) if (m.alignment == Char.Alignment.ENEMY) m.beckon(door);
		return heroes;
	}

	private static void step(float clock, List<Hero> heroes) {
		for (int i = 0; i < 5000; i++) {
			Actor next = earliest(clock);
			if (next == null) return;
			if (act(next, heroes) && next instanceof Hero) ((ActorAccess) next).spdcoop$time(clock + 0.025f);
		}
		throw new IllegalStateException("time stopped moving");
	}

	private static Actor earliest(float limit) {
		Actor next = null;
		float best = limit;
		for (Actor a : ActorAccess.spdcoop$all()) {
			float t = ((ActorAccess) a).spdcoop$time();
			if (t < best || t == best && (next == null || a.actPriority() > next.actPriority())) {
				best = t;
				next = a;
			}
		}
		return next;
	}

	/** Runs one actor with "the hero" set to the one its code is about. True if it used no time. */
	private static boolean act(Actor next, List<Hero> heroes) {
		ActorAccess a = (ActorAccess) next;
		float before = a.spdcoop$time();
		ActorAccess.spdcoop$now(before);
		ActorAccess.spdcoop$current(next);
		Dungeon.hero = heroFor(next, heroes);
		a.spdcoop$act();
		return a.spdcoop$time() == before;
	}

	private static Hero heroFor(Actor a, List<Hero> heroes) {
		if (a instanceof Hero h) return h;
		if (a instanceof Buff b && b.target instanceof Hero h) return h;
		Hero best = heroes.get(0);
		if (a instanceof Char c) {
			Level level = Dungeon.level;
			for (Hero h : heroes) {
				if (h.isAlive() && (!best.isAlive() || level.distance(c.pos, h.pos) < level.distance(c.pos, best.pos))) best = h;
			}
		}
		return best;
	}

	private static void note(Map<String, Integer> errors, Throwable e) {
		while (e.getCause() != null) e = e.getCause();
		StringBuilder at = new StringBuilder(e.getClass().getSimpleName() + " " + e.getMessage());
		int shown = 0;
		for (StackTraceElement s : e.getStackTrace()) {
			if (s.getClassName().startsWith("java.")) continue;
			if (++shown > 4) break;
			at.append(" < ").append(s.getFileName()).append(':').append(s.getLineNumber());
		}
		errors.merge(at.toString(), 1, Integer::sum);
	}

	private static String show(Map<String, Integer> errors) {
		StringBuilder s = new StringBuilder();
		errors.forEach((k, v) -> s.append("\n       ").append(v).append("x ").append(k));
		return s.toString();
	}
}
