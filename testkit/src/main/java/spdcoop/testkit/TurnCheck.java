package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Blazing;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.BodyForm;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClericArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClassArmor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.Trinity;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Mace;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sai;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Flail;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Gloves;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sickle;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Spear;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Rapier;
import spdcoop.realtime.Readied;
import spdcoop.api.SpellKind;
import spdcoop.api.SpellSlot;
import spdcoop.api.Range;
import spdcoop.api.SpellSlots;
import spdcoop.api.KitSlot;
import spdcoop.api.AbilitySlot;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blizzard;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ConfusionGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Inferno;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ParalyticGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.StenchGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Electricity;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Freezing;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Burning;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Levitation;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultLaser;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultSentry;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.BlobImmunity;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Combo;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.duelist.Challenge;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Haste;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MindVision;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.RotLasher;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfMindVision;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Greatsword;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.RoundShield;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sword;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SentryRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.EmptyRoom;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.watabou.utils.GameSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MonkEnergy;
import spdcoop.realtime.Trade;
import spdcoop.realtime.ui.DuelVeil;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.RogueArmor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.rogue.DeathMark;
import java.lang.reflect.Method;
import com.shatteredpixel.shatteredpixeldungeon.plants.Swiftthistle;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.StepAim;
import spdcoop.api.AbilityChoice;
import spdcoop.api.ClassItem;
import spdcoop.api.Difficulty;
import spdcoop.realtime.Acts;
import spdcoop.realtime.ClassButton;
import spdcoop.realtime.HeldWay;
import spdcoop.realtime.Hits;
import spdcoop.realtime.NextInput;
import spdcoop.realtime.Pace;
import spdcoop.realtime.QuickKeys;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtActor;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.Settings;
import spdcoop.realtime.logic.Beat;
import spdcoop.realtime.logic.Move;
import spdcoop.realtime.logic.TurnMeter;
import spdcoop.server.headless.Stage;
import spdcoop.realtime.ui.WalkMark;

/** What the turn circle shows, the walk's end, both paces, and quickslot keys. */
final class TurnCheck {
	interface Report { void check(String name, boolean ok, String detail); }
	/** A fresh floor with one hero on it. */
	interface Floors { Hero open(int depth); }

	private final Report r;
	private final Floors floors;
	private Hero hero;
	private Level level;

	private TurnCheck(Report r, Floors floors) {
		this.r = r;
		this.floors = floors;
	}

	static void run(Report r, Floors floors) {
		TurnCheck c = new TurnCheck(r, floors);
		c.circle();
		c.rhythm();
		c.lasher();
		c.together();
		c.hitAndRun();
		c.marks();
		c.steps();
		c.sentry();
		c.gas();
		c.copies();
		c.keys();
		c.inputs();
		c.damage();
		c.classItem();
		c.onTheButton();
		c.duelist();
		c.unfreezes();
		c.comboSlots();
		c.readied();
		c.flail();
		c.weaponSlots();
		c.monkSlots();
		c.trades();
		c.gear();
		c.deathMarks();
		c.bubble();
		c.lethalHaste();
		c.veil();
		c.trinity();
		c.acts();
		c.heldKey();
		c.heldThrough();
		RealTime.start(false);
	}

	private void circle() {
		int row = open();
		walk(row + 1, 0.05f);
		boolean runsOn = !RealTime.standsStill(hero);
		run(1);
		after(rat(row + 5));
		boolean free = turn().progress(RealTime.real()) == 1 && RealTime.showsFight();
		walk(row + 2, 0.1f);
		float early = turn().progress(RealTime.real());
		boolean stands = RealTime.standsStill(hero);
		run(0.3f);
		float half = turn().progress(RealTime.real());
		run(0.5f);
		float done = turn().progress(RealTime.real());
		r.check("the turn circle fills up over a step in a fight", free && early > 0 && early < 0.25f && half > early + 0.3f && half < 0.75f && done == 1,
				String.format("free %s, then %.2f, %.2f, %.2f", free, early, half, done));
		r.check("the walk's animation ends with the step in a fight, and runs on when it is quiet", stands && runsOn, stands + " " + runsOn);
	}

	/** Standing still, the hero's beat goes on, in time with what the enemy really does. */
	private void rhythm() {
		int row = open();
		Rat rat = after(rat(row + 1));
		rat.paralysed = 0;
		run(1);
		int beats = 0, stuck = 0, bites = Stage.attacks(rat), at = 0;
		float mine = RealTime.heroBeat(), late = 0;
		StringBuilder off = new StringBuilder();
		for (int i = 0; i < 600; i++) {
			float before = RealTime.heroBeat();
			RealTime.tick();
			float now = RealTime.heroBeat();
			if (now < mine) beats++;
			stuck = now == mine ? stuck + 1 : 0;
			late = Math.max(late, stuck);
			mine = now;
			if (Stage.attacks(rat) == bites) continue;
			bites = Stage.attacks(rat);
			at++;
			// It starts over with the bite, give or take one step of the clock.
			if (before < 0.9f && before > 0.04f || RealTime.heroBeat() > 0.08f) off.append(String.format(" %.2f>%.2f", before, RealTime.heroBeat()));
		}
		r.check("standing still in a fight the turn circle keeps the beat", late == 0 && beats >= 19 && beats <= 21, beats + " beats in 15 s, still for " + (int) late);
		r.check("the turn circle starts over as the enemy bites", at >= 19 && off.length() == 0, at + " bites" + off);

		row = open();
		Rat asleep = rat(row + 5);
		asleep.paralysed = 0;
		asleep.state = asleep.SLEEPING; // and looked at right away, before it can wake up
		boolean none = Pace.fighting(hero) && Pace.foe(hero) == null;
		Rat far = after(rat(row + 4)), near = after(rat(row + 2));
		RealTime.tick();
		boolean closest = Pace.foe(hero) == near;
		((RtHero) hero).spdcoop$current(far.id());
		boolean chosen = Pace.foe(hero) == far;
		r.check("the host sends the beat of the enemy the hero fights, else the closest that is after them", none && closest && chosen, none + " " + closest + " " + chosen);
	}

	/** Rooted, strong, and meant to be gone round or burned. In real time it must not be any stronger than that. */
	private void lasher() {
		int row = open();
		RotLasher plant = new RotLasher();
		plant.pos = row + 6;
		com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(plant);
		plant.HP = 10;
		run(10);
		int healed = plant.HP - 10;
		float turn = RealTime.turnSeconds();
		int turns = Math.round(10 / turn);
		hero.HP = hero.HT = 5000;
		hero.pos = row + 5;
		Dungeon.observe();
		int first = 0;
		while (Stage.attacks(plant) == 0 && first < 400) { RealTime.tick(); first++; }
		int before = Stage.attacks(plant);
		run(10);
		int blows = Stage.attacks(plant) - before;
		r.check("a rot lasher heals, notices and strikes no faster than turn by turn", healed >= 5 * (turns - 2) && healed <= 5 * (turns + 1) && first / 40f >= 1.9f * turn && blows >= turns - 2 && blows <= turns + 1,
				healed + " HP in " + turns + " turns, first blow after " + first / 40f / turn + ", then " + blows + " in " + turns);
	}

	/** Whatever moment the player picks, what they do and what every enemy does happens on the same beat. */
	private void together() {
		int hits = 0, bites = 0, steps = 0, chases = 0, worstWait = 0;
		StringBuilder off = new StringBuilder();
		for (int n = 0; n < 24; n++) {
			int row = open();
			hero.belongings.weapon = new Dagger();
			hero.belongings.weapon.identify();
			hero.pos = row + 3;
			Dungeon.observe();
			Rat[] rats = {rat(row + 4), rat(row + 5)};
			for (int i = 0; i < 2; i++) {
				rats[i].aggro(hero);
				rats[i].state = rats[i].HUNTING;
				run((1 + n * (i + 3) % 13) / 40f); // each starts at a moment of its own
				rats[i].paralysed = 0;
			}
			run(2.5f + n / 40f);
			if (hero.handle(rats[0].pos)) hero.next();
			int first = 0;
			while (Stage.attacks(hero) == 0 && first < 80) { RealTime.tick(); first++; }
			worstWait = Math.max(worstWait, first);
			int[] was = {Stage.attacks(hero), Stage.attacks(rats[0]), Stage.attacks(rats[1])};
			int[] at = {hero.pos, rats[0].pos, rats[1].pos};
			run(1);
			for (int i = 0; i < 3; i++) at[i] = (i == 0 ? hero : rats[i - 1]).pos;
			for (int i = 0; i < 3; i++) was[i] = Stage.attacks(i == 0 ? hero : rats[i - 1]);
			for (int t = 0; t < 400; t++) {
				if (t == 200 + n && hero.handle(row)) hero.next(); // walk away: they follow, step for step
				RealTime.tick();
				float phase = Beat.phase(RealTime.world());
				for (int i = 0; i < 3; i++) {
					Char c = i == 0 ? hero : rats[i - 1];
					boolean hit = Stage.attacks(c) != was[i], step = c.pos != at[i];
					if (!hit && !step) continue;
					was[i] = Stage.attacks(c);
					at[i] = c.pos;
					if (step) steps++;
					if (step && i > 0) chases++;
					else if (i == 0) hits++;
					else bites++;
					// The clock moves a thirtieth of a turn at a time.
					if (phase > (i == 0 && step ? 0.3f : 0.07f)) off.append(String.format(" %d:%s%s %.2f", n, i == 0 ? "hero" : "rat", step ? " step" : "", phase));
				}
			}
		}
		r.check("the hero's and the enemies' turns happen together", off.length() == 0 && hits > 100 && bites > 200 && chases >= 40,
				hits + " hits, " + bites + " bites, " + steps + " steps, " + chases + " of them chasing" + (off.length() > 300 ? off.substring(0, 300) : off));
		int row = open();
		hero.belongings.weapon = new Greatsword(); // far too heavy
		hero.belongings.weapon.identify();
		Rat rat = after(rat(row + 1));
		rat.paralysed = 0;
		rat.HP = rat.HT = 1_000_000;
		float delay = hero.attackDelay();
		if (hero.handle(rat.pos)) hero.next();
		for (int i = 0; i < 80 && Stage.attacks(hero) == 0; i++) RealTime.tick();
		int swings = 0, late = 0, before = Stage.attacks(hero);
		float began = RealTime.world(), last = began;
		for (int i = 0; i < 40 * 90; i++) {
			RealTime.tick();
			if (Stage.attacks(hero) == before) continue;
			before = Stage.attacks(hero);
			swings++;
			last = RealTime.world();
			if (Beat.phase(last) > 0.07f) late++;
		}
		float each = (last - began) / swings;
		r.check("a weapon that is too heavy stays on the beat and is as slow as it should be", late == 0 && Math.abs(each / delay - 1) < 0.05f,
				String.format("%d swings, %d off the beat, %.2f turns each of %.2f", swings, late, each, delay));
		r.check("a click waits no longer than for the next beat", worstWait <= 31, String.format("%.2f s", worstWait * RealTime.DT));
	}

	/** How long a chasing rat's steps take, and the hero's in its sight. A choice stored by an older version changes nothing. */
	private void steps() {
		StringBuilder seen = new StringBuilder();
		boolean ok = true;
		for (Difficulty d : Difficulty.values()) {
			Settings.chooseDifficulty(d);
			open();
			GameSettings.put("spdcoop_slow_combat", false);
			GameSettings.put("spdcoop_slow_combat_" + GamesInProgress.curSlot, false);
			Rat rat = after(rat(hero.pos + 5));
			float mob = stride(rat, () -> rat.paralysed = 0);
			float mine = Pace.heroStep(hero) * RealTime.turnSeconds();
			ok &= Pace.fighting(hero) && Math.abs(mob - 0.75f) < 0.04f && Math.abs(mine - 0.75f) < 0.01f;
			seen.append(d).append(String.format(": hero %.2f s, rat %.2f s; ", mine, mob));
		}
		Settings.chooseDifficulty(Difficulty.NORMAL);
		r.check("every difficulty goes by turns in a fight", ok, seen.toString());
	}

	/** Whoever runs through the room of a sentry is fired at after as many steps as in the original, on Easy too, and once a turn from then on. */
	private void sentry() {
		StringBuilder seen = new StringBuilder();
		boolean ok = true;
		try {
			for (Difficulty d : new Difficulty[] {Difficulty.EASY, Difficulty.NORMAL}) {
				Settings.chooseDifficulty(d);
				int row = open(), w = level.width();
				EmptyRoom room = new EmptyRoom();
				room.set(row % w, row / w - 1, row % w + 6, row / w + 1); // the first cell is its wall
				SentryRoom.Sentry s = new SentryRoom.Sentry();
				s.pos = row + 5;
				set(s, "room", room);
				set(s, "initialChargeDelay", 8 / 3f + 0.1f);
				set(s, "curChargeDelay", 8 / 3f + 0.1f);
				for (int x = 1; x <= 4; x++) level.map[row + x] = Terrain.EMPTY_SP;
				level.mobs.add(s);
				Stage.dress(s);
				Actor.add(s);
				run(0.5f);
				boolean outside = !Pace.fighting(hero);
				if (hero.handle(row + 4)) hero.next();
				List<Float> shots = new ArrayList<>();
				float from = -1, before = 99;
				int at = -1;
				for (int i = 0; i < 400 && shots.size() < 3; i++) {
					RealTime.tick();
					if (from < 0 && hero.pos != row) from = RealTime.world();
					// The first look takes the walk away, as the original does, so that nobody goes on by mistake.
					if (from >= 0 && hero.curAction == null && hero.pos < row + 4 && hero.handle(row + 4)) hero.next();
					float left = (float) field("curChargeDelay").get(s);
					if (left > before + 0.5f && from >= 0) {
						if (shots.isEmpty()) at = hero.pos - row;
						shots.add(RealTime.world() - from);
					}
					before = left;
				}
				ok &= outside && shots.size() == 3 && shots.get(0) > 1.6f && shots.get(0) < 2 && at <= 3 && Math.abs(shots.get(2) - shots.get(1) - 1) < 0.15f;
				seen.append(d).append(": quiet outside ").append(outside).append(", shots after ").append(shots).append(" turns, the first at tile ").append(at).append("; ");
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		} finally {
			Settings.chooseDifficulty(Difficulty.NORMAL);
		}
		r.check("a sentry fires at whoever runs through its room as soon as in the original", ok, seen.toString());
	}

	/** Five tiles of gas hit as often as in the original: once for each, whenever the hero walks in. */
	private void gas() {
		List<Integer> hits = new ArrayList<>();
		for (int k = 0; k < 10; k++) {
			int row = open();
			for (int x = 0; x <= 5; x++) GameScene.add(Blob.seed(row + x, 1000, ToxicGas.class));
			hero.pos = row;
			run((k + 0.5f) / 10); // never just as it hits, when it could count for either tile
			float there = -1;
			int n = 0, hp = hero.HP;
			if (hero.handle(row + 5)) hero.next();
			for (int i = 0; i < 800 && (there < 0 || RealTime.world() - there < 0.99f); i++) {
				if (hero.pos < row + 5 && hero.curAction == null && hero.handle(row + 5)) hero.next();
				int from = hero.pos;
				RealTime.tick();
				if (hero.HP < hp && from != row) n++;
				hp = hero.HP;
				if (there < 0 && hero.pos == row + 5) there = RealTime.world();
			}
			hits.add(n);
		}
		r.check("walking through five tiles of gas hurts five times", hits.stream().allMatch(n -> n == 5), "" + hits);

		StringBuilder bad = new StringBuilder();
		for (Class<? extends Blob> c : List.of(ToxicGas.class, CorrosiveGas.class, ParalyticGas.class, ConfusionGas.class, StenchGas.class, Inferno.class, Blizzard.class, Fire.class, Freezing.class, Electricity.class)) {
			open();
			boolean before = Pace.fighting(hero);
			GameScene.add(Blob.seed(hero.pos, 1000, c));
			boolean in = Pace.fighting(hero);
			Buff.affect(hero, BlobImmunity.class, 20);
			if (before || !in || !Pace.fighting(hero)) bad.append(' ').append(c.getSimpleName()).append(before).append(in);
		}
		r.check("every gas starts the pace of a fight, also for who is immune to it, and so do fire, frost and electricity", bad.length() == 0, bad.toString());

		bad.setLength(0);
		for (Class<? extends Buff> c : List.of(Burning.class, Ooze.class)) {
			open();
			Buff b = Buff.affect(hero, c);
			boolean with = Pace.fighting(hero);
			b.detach();
			if (!with || Pace.fighting(hero)) bad.append(' ').append(c.getSimpleName()).append(with);
		}
		open();
		Buff.affect(hero, Levitation.class);
		if (Pace.fighting(hero)) bad.append(" levitation");
		hero.buff(Levitation.class).detach();
		r.check("so do burning and ooze, until they end, and levitation does not", bad.length() == 0, bad.toString());

		bad.setLength(0);
		for (int k = 0; k < 3; k++) {
			int row = open(), w = level.width();
			Room pit = k == 0 ? new com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretChestChasmRoom() : new com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom();
			pit.set(row % w, row / w - 1, row % w + 5, row / w + 1); // the first cell is its wall
			try {
				java.lang.reflect.Field rooms = RegularLevel.class.getDeclaredField("rooms");
				rooms.setAccessible(true);
				ArrayList<Room> all = new ArrayList<>(List.of(pit));
				all.addAll(((RegularLevel) level).rooms());
				rooms.set(level, all);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			if (k < 2) level.map[row + 3] = Terrain.CHASM;
			boolean outside = Pace.fighting(hero);
			hero.pos = row + 1;
			if (outside || Pace.fighting(hero) != k < 2) bad.append(' ').append(k).append(outside);
			hero.pos = row;
		}
		r.check("the two rooms with chests beyond a pit go by turns, and one with traps instead does not", bad.length() == 0, bad.toString());

		bad.setLength(0);
		for (Mob m : new Mob[] {new VaultSentry(), new VaultLaser(), null}) {
			int row = open();
			Room here = ((RegularLevel) level).room(row);
			int far = -1;
			for (int c = 0; c < level.length() && far < 0; c++) if (plain(c) && !here.inside(level.cellToPoint(c))) far = c;
			if (m == null) level.setTrap(new VaultLevel.VaultFlameTrap(), row + 1);
			else {
				m.pos = row + 1;
				level.mobs.add(m);
			}
			boolean in = Pace.fighting(hero);
			hero.pos = far;
			if (!in || Pace.fighting(hero)) bad.append(' ').append(m == null ? "flames" : m.getClass().getSimpleName()).append(in);
		}
		r.check("a room with a scanning sentry, a laser or flame traps of the vault goes by turns, and no other", bad.length() == 0, bad.toString());
	}

	/** A Corrupting weapon and the curse of Multiplicity copy an enemy in the middle of a step. No time passes with that, and the copy does not stand still. */
	private void copies() {
		Mace mace = new Mace();
		for (boolean curse : new boolean[] {true, false}) {
			int at = open();
			hero.heroClass = HeroClass.DUELIST;
			hero.STR = 30;
			hero.belongings.weapon = mace;
			mace.activate(hero);
			Rat rat = rat(at + 2);
			run(300); // the longer it has been running, the more there was to catch up with
			MeleeWeapon.Charger c = hero.buff(MeleeWeapon.Charger.class);
			c.charges = 0;
			c.partialCharge = 0;
			int trips = RealTime.loopTrips();
			float world = RealTime.world();
			Actor.add(new Actor() {
				@Override
				protected boolean act() {
					if (curse) {
						Mob copy = com.shatteredpixel.shatteredpixeldungeon.items.armor.curses.Multiplicity.duplicate(rat);
						copy.pos = at + 4;
						GameScene.add(copy);
					} else {
						Buff by = Buff.affect(rat, com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Corrupting.CorruptingTracker.class);
						rat.HP = 0;
						Actor.remove(rat);
						level.mobs.remove(rat);
						by.detach();
					}
					Actor.remove(this);
					return true;
				}
			});
			run(2);
			Mob copy = null;
			for (Mob m : level.mobs) if (m != rat && m instanceof Rat) copy = m;
			float passed = RealTime.world() - world, waits = copy == null ? 999 : ((RtActor) copy).spdcoop$rtTime() - RealTime.world();
			r.check(curse ? "the curse of Multiplicity lets no time pass, and recharges nothing" : "a Corrupting weapon lets no time pass, and its ally lives and acts",
					copy != null && copy.isAlive() && copy.alignment == (curse ? Char.Alignment.ENEMY : Char.Alignment.ALLY) && Actor.all().contains(copy) && c.charges == 0 && c.partialCharge < 0.1f && passed < 4 && waits < 2 && RealTime.loopTrips() == trips,
					c.charges + " + " + c.partialCharge + ", " + passed + " turns, the copy " + copy + " waits " + waits + ", " + (RealTime.loopTrips() - trips) + " trips");
		}

		// A heavy blow costs a charge, and is named once it has landed.
		int row = open();
		hero.heroClass = HeroClass.DUELIST;
		hero.STR = 30;
		hero.belongings.weapon = mace;
		mace.activate(hero);
		Mob foe = rat(row + 1);
		run(1.5f);
		hero.buff(MeleeWeapon.Charger.class).charges = 2;
		List<String> said = new ArrayList<>();
		var sink = Stage.sink;
		Stage.sink = new spdcoop.server.Stands.Sink() {
			@Override public void record(String what) {}
			@Override public void status(Char who, int color, String text, int icon) { if (who == hero) said.add(text); }
		};
		mace.execute(hero, "ABILITY");
		run(1);
		boolean quiet = Readied.is(hero) && !said.contains("Heavy Blow") && hero.buff(MeleeWeapon.Charger.class).charges == 1;
		com.watabou.utils.Bundle saved = new com.watabou.utils.Bundle();
		hero.buff(MeleeWeapon.Charger.class).storeInBundle(saved);
		MeleeWeapon.Charger loaded = new MeleeWeapon.Charger();
		loaded.restoreFromBundle(saved);
		quiet &= loaded.charges == 2; // it is not readied any more then
		hero.belongings.weapon = null;
		run(0.1f);
		quiet &= !Readied.is(hero) && hero.buff(MeleeWeapon.Charger.class).charges == 2;
		hero.belongings.weapon = mace;
		hero.buff(MeleeWeapon.Charger.class).charges = 1;
		mace.execute(hero, "ABILITY");
		mace.execute(hero, "ABILITY"); // without another charge
		quiet &= Readied.is(hero) && hero.buff(MeleeWeapon.Charger.class).charges == 0;
		if (hero.handle(foe.pos)) hero.next();
		run(2);
		Stage.sink = sink;
		r.check("a heavy blow costs a charge when it is readied, which comes back if it cannot be used, and is named when it lands", quiet && said.stream().filter("Heavy Blow"::equals).count() == 1 && hero.buff(MeleeWeapon.Charger.class).charges == 0, quiet + " " + said + " " + hero.buff(MeleeWeapon.Charger.class).charges);
		hero.belongings.weapon = null;
		hero.heroClass = HeroClass.WARRIOR;
	}

	private static java.lang.reflect.Field field(String name) throws ReflectiveOperationException {
		java.lang.reflect.Field f = SentryRoom.Sentry.class.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	private static void set(SentryRoom.Sentry s, String name, Object value) throws ReflectiveOperationException { field(name).set(s, value); }

	/** Seconds between two steps of {@code c}, the first pause left out. */
	private float stride(Char c, Runnable go) {
		go.run();
		int last = c.pos, steps = 0;
		float first = 0, now = 0;
		for (int i = 0; i < 400 && steps < 4; i++) {
			RealTime.tick();
			if (c.pos == last) continue;
			last = c.pos;
			now = RealTime.real();
			if (steps++ == 0) first = now;
		}
		return steps < 2 ? -1 : (now - first) / (steps - 1);
	}

	private void keys() {
		int row = open();
		List<Integer> used = new ArrayList<>();
		boolean toolbar = !QuickKeys.key(0, true) && !QuickKeys.key(0, false);
		// A long walk, and a key on the way.
		if (hero.handle(row + 4)) hero.next();
		RealTime.tick();
		boolean taken = QuickKeys.key(2, true);
		int when = -1;
		for (int i = 0; i < 80; i++) {
			RealTime.tick();
			QuickKeys.frame(RealTime.DT, used::add);
			if (when < 0 && !used.isEmpty()) {
				when = hero.pos - row;
				hero.spendAndNext(1); // whatever it was keeps the hero busy, with the key still down
				RealTime.tick();
				QuickKeys.key(2, false);
			}
		}
		r.check("a quickslot key pressed on the way stops the hero and is used once", toolbar && taken && used.equals(List.of(2)) && when >= 1 && when <= 2 && hero.pos == row + when,
				toolbar + " " + taken + ", used " + used + " after " + when + " tiles");

		// The class ability waits its turn in the same way.
		run(1.5f);
		used.clear();
		boolean free = !QuickKeys.key(QuickKeys.ABILITY, true) && !QuickKeys.key(QuickKeys.ABILITY, false);
		hero.spendAndNext(1);
		RealTime.tick();
		boolean waits = QuickKeys.key(QuickKeys.ABILITY, true) && QuickKeys.key(QuickKeys.ABILITY, false);
		for (int i = 0; i < 80; i++) {
			RealTime.tick();
			QuickKeys.frame(RealTime.DT, n -> used.add(hero.ready ? n : -1));
		}
		r.check("an ability pressed while busy is used once, when the hero is free", free && waits && used.equals(List.of(QuickKeys.ABILITY)), free + " " + waits + " " + used);

		// Down while free, up while busy.
		run(1.5f);
		used.clear();
		boolean down = !QuickKeys.key(1, true);
		hero.spendAndNext(1);
		RealTime.tick();
		QuickKeys.key(1, false);
		for (int i = 0; i < 80; i++) {
			RealTime.tick();
			QuickKeys.frame(RealTime.DT, used::add);
		}
		r.check("a key let go of too late still counts", down && used.equals(List.of(1)), "used " + used);
	}

	/** The latest click counts, and is what comes right after the turn under way. */
	private void inputs() {
		StringBuilder seen = new StringBuilder();
		boolean ok = true;
		for (int k = 0; k < 3; k++) {
			Settings.chooseDifficulty(k == 2 ? Difficulty.EASY : Difficulty.NORMAL);
			int row = open();
			if (k > 0) after(rat(row + 5));
			hero.pos = row + 2;
			Dungeon.observe();
			run(0.5f);
			if (hero.handle(row)) hero.next();
			for (int i = 0; i < 80 && hero.pos == row + 2; i++) RealTime.tick();
			int first = hero.pos;
			float began = RealTime.real(), turned = 0;
			RealTime.tick();
			NextInput.click(row);
			NextInput.click(row + 3); // thinks better of it
			hero.interrupt(); // is hit
			int least = first;
			for (int i = 0; i < 160; i++) {
				RealTime.tick();
				least = Math.min(least, hero.pos);
				if (turned == 0 && hero.pos != first) turned = RealTime.real() - began;
			}
			ok &= first == row + 1 && least == first && hero.pos == row + 3 && Math.abs(turned - (k > 0 ? 0.75f : 0.15f)) < 0.08f;
			seen.append(String.format("%s: at %d, no further than %d, ends at %d, turned after %.2f s; ", new String[] {"quiet", "fight", "easy"}[k], first - row, least - row, hero.pos - row, turned));
		}
		Settings.chooseDifficulty(Difficulty.NORMAL);
		r.check("a click during a step takes the place of the one before, even when the hero is hit", ok, seen.toString());

		int row = open();
		hero.busy(); // opens a chest, say
		((RtActor) hero).spdcoop$parked(true);
		((RtActor) hero).spdcoop$parkedAt(RealTime.real());
		NextInput.click(row + 2);
		NextInput.click(row + 1);
		for (int i = 0; i < 20; i++) frame();
		boolean waited = hero.pos == row;
		hero.spendAndNext(0);
		for (int i = 0; i < 40; i++) frame();
		r.check("what is half done ends first, and then the last click counts", waited && hero.pos == row + 1, waited + ", at " + (hero.pos - row));
	}

	private static void frame() {
		RealTime.tick();
		NextInput.frame(RealTime.DT);
	}

	/** What the bars of the fight show adds up to what was lost. */
	private void damage() {
		int row = open();
		hero.belongings.weapon = new Dagger();
		hero.belongings.weapon.identify();
		Rat rat = after(rat(row + 1));
		rat.paralysed = 0;
		int its = rat.HP;
		RealTime.takeHits();
		if (hero.handle(rat.pos)) hero.next();
		int dealt = 0, taken = 0, lost = 0;
		for (int i = 0; i < 1200; i++) {
			int before = hero.HP;
			RealTime.tick();
			for (Hits.Hit h : RealTime.takeHits()) {
				if (h.by() == hero.id()) dealt += h.damage();
				if (h.by() == rat.id()) taken += h.damage();
			}
			lost += Math.max(0, before - hero.HP);
		}
		r.check("every blow is told with who dealt it", dealt > 0 && taken > 0 && dealt == its - rat.HP && taken >= lost && taken <= lost * 1.3f + 5, // points healed in the same moment hide some lost
				dealt + " of " + (its - rat.HP) + ", " + taken + " of " + lost);
	}

	/** What a player puts on the ability button is used in place of the usual, and only by that hero in that run. */
	private void onTheButton() {
		open();
		boolean none = !ClassButton.press();
		CloakOfShadows cloak = new CloakOfShadows();
		hero.heroClass = HeroClass.ROGUE;
		hero.belongings.artifact = cloak;
		boolean usual = ClassItem.onButton(hero) == cloak && !AbilityChoice.made(hero);
		PotionOfHaste potion = new PotionOfHaste();
		potion.identify();
		potion.collect();
		AbilityChoice.choose(hero, potion);
		boolean there = ClassItem.onButton(hero) == potion;
		run(1.5f);
		ClassButton.press();
		run(1.5f);
		boolean drunk = hero.buff(Haste.class) != null, left = AbilityChoice.made(hero) && ClassItem.onButton(hero) == null, says = ClassButton.press();
		PotionOfHaste more = new PotionOfHaste();
		more.collect();
		boolean again = ClassItem.onButton(hero) == more;
		hero.heroClass = HeroClass.MAGE;
		boolean others = !AbilityChoice.made(hero);
		hero.heroClass = HeroClass.ROGUE;
		Dungeon.seed++;
		boolean runs = !AbilityChoice.made(hero);
		Dungeon.seed--;
		// An extra ability has one of its own, and nothing to begin with.
		boolean empty = !ClassButton.press("EXTRA_1") && ClassItem.onButton(hero, "EXTRA_1") == null;
		PotionOfMindVision sight = new PotionOfMindVision();
		sight.identify();
		sight.collect();
		AbilityChoice.choose(hero, "EXTRA_1", sight);
		boolean apart = ClassItem.onButton(hero) == more && ClassItem.onButton(hero, "EXTRA_1") == sight && ClassItem.onButton(hero, "EXTRA_2") == null;
		hero.spendAndNext(1); // busy: it has to wait
		RealTime.tick();
		ClassButton.press("EXTRA_1");
		for (int i = 0; i < 80; i++) {
			RealTime.tick();
			QuickKeys.frame(RealTime.DT, n -> { if (n == QuickKeys.CLASS_ITEM) ClassButton.again(); });
		}
		boolean seen = hero.buff(MindVision.class) != null && ClassItem.onButton(hero, "EXTRA_1") == null && more.quantity() == 1;
		AbilityChoice.choose(hero, "EXTRA_1", null);
		r.check("an extra ability has an item of its own", empty && apart && seen && !AbilityChoice.made(hero, "EXTRA_1"), empty + " " + apart + " " + seen);
		AbilityChoice.choose(hero, null);
		boolean back = ClassItem.onButton(hero) == cloak;
		hero.heroClass = HeroClass.WARRIOR;
		r.check("an item on the ability button is used from there", none && usual && there && drunk && left && says && again && others && runs && back,
				none + " " + usual + " " + there + " " + drunk + " " + left + " " + says + " " + again + " " + others + " " + runs + " " + back);
	}

	/** Hers is the ability of the weapon in her hand, whatever that is, until she puts something else there. */
	private void duelist() {
		int row = open();
		hero.heroClass = HeroClass.DUELIST;
		RoundShield shield = new RoundShield();
		Sword sword = new Sword();
		PotionOfHaste potion = new PotionOfHaste();
		potion.collect();
		AbilityChoice.choose(hero, potion);
		boolean other = ClassItem.onButton(hero) == potion;
		AbilityChoice.chooseOwn(hero, "EXTRA_1");
		boolean own = AbilityChoice.own(hero, "EXTRA_1") && AbilityChoice.made(hero, "EXTRA_1") && ClassItem.onButton(hero, "EXTRA_1") == null;
		AbilityChoice.choose(hero, null);
		hero.STR = 30;
		hero.belongings.weapon = shield;
		shield.activate(hero);
		run(1.5f);
		Dagger second = new Dagger();
		hero.belongings.secondWep = second;
		AbilityChoice.choose(hero, "EXTRA_1", second);
		boolean usual = other && own && !AbilityChoice.made(hero) && ClassItem.onButton(hero) == shield && ClassItem.onButton(hero, "EXTRA_1") == second;
		Sword swapped = new Sword();
		hero.belongings.secondWep = swapped;
		usual &= ClassItem.onButton(hero, "EXTRA_1") == swapped;
		AbilityChoice.choose(hero, "EXTRA_1", null);
		hero.belongings.secondWep = null;
		ClassButton.press();
		run(0.5f);
		boolean guards = hero.buff(RoundShield.GuardTracker.class) != null;
		run(3);
		hero.belongings.weapon = sword;
		sword.activate(hero);
		Mob rat = rat(row + 1);
		int health = rat.HP;
		hero.buff(MeleeWeapon.Charger.class).charges = 2;
		int[] asked = {0};
		var before = Stage.asker;
		Stage.asker = new Stage.Asker() { // whoever plays picks the rat
			@Override public void cell(CellSelector.Listener listener) {
				asked[0]++;
				listener.onSelect(rat.pos);
			}
			@Override public void item(WndBag.ItemSelector selector) {}
			@Override public void window(Window window) {}
		};
		ClassButton.press();
		if (hero.handle(rat.pos)) hero.next(); // it comes with the attack
		run(1);
		Stage.asker = before;
		boolean asks = asked[0] == 0 && !ClassItem.aimed(sword) && rat.HP < health;
		boolean spent = hero.buff(MeleeWeapon.Charger.class).charges < 2;
		Dagger knife = new Dagger();
		boolean blade = !ClassItem.aimed(knife); // it is only put on
		hero.belongings.weapon = knife;
		blade &= !ClassItem.atEnemies(knife) && ClassItem.aimed(knife);
		hero.belongings.weapon = sword;
		boolean walks = walks();
		hero.belongings.weapon = null;
		boolean bare = !ClassButton.press();
		hero.heroClass = HeroClass.WARRIOR;
		r.check("the ability button of a duelist uses her weapon, unless she puts something else there", usual && guards && asks && spent && blade && walks && bare,
				usual + " " + guards + " " + asks + " " + spent + " (" + health + " to " + rat.HP + ") " + blade + " " + bare);
	}

	/** Her weapon in a quickslot stands for whatever she holds in that hand. */
	private void weaponSlots() {
		open();
		hero.heroClass = HeroClass.DUELIST;
		hero.subClass = HeroSubClass.CHAMPION;
		hero.STR = 30;
		Rapier rapier = new Rapier();
		Dagger dagger = new Dagger();
		hero.belongings.weapon = rapier;
		hero.belongings.secondWep = dagger;
		rapier.activate(hero);
		run(1.5f);
		hero.buff(MeleeWeapon.Charger.class).charges = 5;
		SpellSlots.put(3, (KitSlot) AbilitySlot.of(hero, rapier));
		SpellSlots.put(4, (KitSlot) AbilitySlot.of(hero, dagger));
		Item first = Dungeon.quickslot.getItem(3), second = Dungeon.quickslot.getItem(4);
		boolean there = first instanceof AbilitySlot && second instanceof AbilitySlot && first.image == rapier.image && second.image == dagger.image && AbilitySlot.of(hero, new Rapier()) == null;
		first.execute(hero);
		boolean lunge = Readied.is(hero);
		first.execute(hero);
		boolean stays = Readied.is(hero);
		RoundShield shield = new RoundShield();
		hero.belongings.weapon = shield;
		SpellSlots.frame();
		boolean new1 = Dungeon.quickslot.getItem(3) == first && first.image == shield.image;
		first.execute(hero);
		run(0.5f);
		boolean guards = hero.buff(RoundShield.GuardTracker.class) != null;
		run(2);
		hero.belongings.weapon = null;
		int charges = hero.buff(MeleeWeapon.Charger.class).charges;
		first.execute(hero);
		SpellSlots.frame();
		boolean none = first.image != shield.image && hero.buff(MeleeWeapon.Charger.class).charges == charges && first.status() == null;
		SpellSlots.forget(3);
		SpellSlots.forget(4);
		hero.belongings.secondWep = null;
		hero.subClass = HeroSubClass.NONE;
		hero.heroClass = HeroClass.WARRIOR;
		SpellSlots.frame();
		r.check("a duelist's weapon in a quickslot is whatever she holds", there && lunge && stays && new1 && guards && none, there + " " + lunge + " " + stays + " " + new1 + " " + guards + " " + none);
	}

	/** What needs no aiming is held ready until somebody comes into its reach. Everything else locks on to those in reach only. */
	private void readied() {
		int row = open();
		hero.heroClass = HeroClass.DUELIST;
		hero.STR = 30;
		int[] asked = {0};
		var before = Stage.asker;
		Stage.asker = new Stage.Asker() {
			@Override public void cell(CellSelector.Listener listener) { asked[0]++; }
			@Override public void item(WndBag.ItemSelector selector) {}
			@Override public void window(Window window) {}
		};
		StringBuilder what = new StringBuilder();
		boolean all = true;
		for (MeleeWeapon w : new MeleeWeapon[] {new Rapier(), new Spear(), new Sickle(), new Mace(), new Gloves()}) {
			row = open();
			hero.STR = 30;
			hero.heroClass = HeroClass.DUELIST;
			hero.belongings.weapon = w;
			w.activate(hero);
			Mob rat = rat(row + 5);
			run(1.5f);
			hero.buff(MeleeWeapon.Charger.class).charges = 5;
			w.execute(hero, "ABILITY");
			run(2);
			boolean waits = Readied.is(hero) && rat.HP == rat.HT && hero.buff(MeleeWeapon.Charger.class).charges == 4 && !w.usesTargeting && !ClassItem.aimed(w);
			rat.pos = w instanceof Rapier || w instanceof Spear ? hero.pos + 2 : hero.pos + 1;
			if (!Range.gap(w)) { // it waits for the attack itself, and not for somebody to be there
				if (hero.handle(rat.pos)) hero.next();
			}
			run(2);
			boolean hits = !Readied.is(hero) && rat.HP < rat.HT && hero.buff(MeleeWeapon.Charger.class).charges == 4;
			rat.pos = row + 6;
			hero.buff(MeleeWeapon.Charger.class).charges = 5;
			w.execute(hero, "ABILITY");
			boolean on = Readied.is(hero);
			w.execute(hero, "ABILITY");
			boolean stays = Readied.is(hero);
			all &= waits && hits && on && stays;
			what.append(w.getClass().getSimpleName()).append(' ').append(waits).append(' ').append(hits).append(' ').append(on).append(' ').append(stays).append(", ");
		}
		row = open();
		hero.heroClass = HeroClass.DUELIST;
		Sword sword = new Sword();
		hero.belongings.weapon = sword;
		sword.activate(hero);
		Mob near = rat(row + 1), far = rat(row + 3);
		int how = Range.of(hero, sword), spear = Range.of(hero, new Spear());
		boolean reach = Range.fits(how, near) && !Range.fits(how, far) && !Range.fits(spear, near) && Range.fits(Range.tiles(3), far) && !Range.fits(Range.tiles(2), far) && !Range.fits(Range.tiles(0), near);
		Stage.asker = before;
		hero.belongings.weapon = null;
		hero.heroClass = HeroClass.WARRIOR;
		r.check("a lunge and a spike wait for somebody in reach, and a harvest, heavy blow and combo strike for the next attack", all && asked[0] == 0 && reach, what + "asked " + asked[0] + ", " + reach);
	}

	/** A flail spins up by itself after one press, and stays so until it hits somebody or is put away. */
	private void flail() {
		int row = open();
		hero.heroClass = HeroClass.DUELIST;
		hero.STR = 30;
		Flail flail = new Flail();
		hero.belongings.weapon = flail;
		flail.activate(hero);
		run(1.5f);
		hero.buff(MeleeWeapon.Charger.class).charges = 2;
		flail.execute(hero, "ABILITY");
		Flail.SpinAbilityTracker spin = hero.buff(Flail.SpinAbilityTracker.class);
		StringBuilder went = new StringBuilder();
		for (int i = 0; i < 200; i++) {
			if (went.length() == 0 || went.charAt(went.length() - 1) != (char) ('0' + spin.spins)) went.append(spin.spins);
			run(RealTime.DT);
		}
		run(20);
		flail.execute(hero, "ABILITY");
		boolean stays = hero.buff(Flail.SpinAbilityTracker.class) == spin && spin.spins == 3 && "3".equals(spin.iconTextDisplay()) && hero.buff(MeleeWeapon.Charger.class).charges == 1;
		Mob rat = rat(row + 1);
		int health = rat.HP;
		if (hero.handle(rat.pos)) hero.next();
		run(1);
		int dealt = health - rat.HP;
		boolean hits = hero.buff(Flail.SpinAbilityTracker.class) == null && dealt >= 3 * 8;
		hero.buff(MeleeWeapon.Charger.class).charges = 2;
		rat.pos = row + 6;
		run(2);
		flail.execute(hero, "ABILITY");
		hero.belongings.weapon = null;
		run(3);
		boolean away = hero.buff(Flail.SpinAbilityTracker.class) == null;
		hero.heroClass = HeroClass.WARRIOR;
		r.check("a flail spins up by itself to 3 and stays there until it hits", went.toString().equals("123") && stays && hits && away, went + " " + stays + " " + hits + " " + dealt + " " + away);
	}

	/** The forms of a Trinity: the spell assigns and uses, and from a quickslot it uses at once. */
	private void trinity() {
		open();
		hero.heroClass = HeroClass.CLERIC;
		Trinity trinity = new Trinity();
		hero.armorAbility = trinity;
		hero.talents.get(3).put(Talent.BODY_FORM, 2);
		ClassArmor armor = new ClericArmor();
		armor.charge = 100;
		hero.belongings.armor = armor;
		HolyTome tome = new HolyTome();
		tome.identify();
		hero.belongings.artifact = tome;
		tome.activate(hero);
		run(1);
		List<Window> shown = new ArrayList<>();
		var before = Stage.asker;
		Stage.asker = new Stage.Asker() {
			@Override public void cell(CellSelector.Listener listener) {}
			@Override public void item(WndBag.ItemSelector selector) {}
			@Override public void window(Window window) { shown.add(window); }
		};
		tome.directCharge(5);
		SpellSlot.cast(tome, hero, BodyForm.INSTANCE);
		boolean assigns = shown.size() == 1 && shown.get(0) instanceof Trinity.WndItemtypeSelect;
		shown.clear();
		BodyForm.INSTANCE.onCast(tome, hero);
		boolean asks = shown.size() == 1 && shown.get(0) instanceof WndOptions && buttons(shown.get(0)) == 1;
		try {
			var f = Trinity.class.getDeclaredField("bodyForm");
			f.setAccessible(true);
			f.set(trinity, new Blazing());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		shown.clear();
		BodyForm.INSTANCE.onCast(tome, hero);
		asks &= shown.size() == 1 && shown.get(0) instanceof WndOptions && buttons(shown.get(0)) == 2;
		shown.clear();
		SpellSlot.cast(tome, hero, BodyForm.INSTANCE);
		boolean uses = shown.isEmpty() && hero.buff(BodyForm.BodyFormBuff.class) != null && armor.charge < 100;
		float left = armor.charge;
		armor.charge = 0;
		hero.buff(BodyForm.BodyFormBuff.class).detach();
		run(2);
		SpellSlot.cast(tome, hero, BodyForm.INSTANCE);
		boolean refuses = hero.buff(BodyForm.BodyFormBuff.class) == null;
		Stage.asker = before;
		hero.heroClass = HeroClass.WARRIOR;
		hero.armorAbility = null;
		hero.talents.get(3).remove(Talent.BODY_FORM);
		hero.belongings.armor = null;
		hero.belongings.artifact = null;
		r.check("a form of the Trinity is assigned and used from its spell, and used at once from a quickslot", assigns && asks && uses && refuses && SpellKind.of(BodyForm.INSTANCE) == SpellKind.TRINITY,
				assigns + " " + asks + " " + uses + " " + left + " " + refuses);
	}

	private static int buttons(Window w) {
		int n = 0;
		try {
			var f = com.watabou.noosa.Group.class.getDeclaredField("members");
			f.setAccessible(true);
			for (Object o : (List<?>) f.get(w)) if (o instanceof com.shatteredpixel.shatteredpixeldungeon.ui.RedButton) n++;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return n;
	}

	/** The moves of a combo in quickslots: they say what is missing, and work once there is enough of it. */
	private void comboSlots() {
		int row = open();
		hero.subClass = HeroSubClass.GLADIATOR;
		SpellSlots.frame();
		List<AbilitySlot> all = AbilitySlot.parts(hero);
		AbilitySlot parry = all.stream().filter(a -> a.move == Combo.ComboMove.PARRY).findAny().get(), slam = all.stream().filter(a -> a.move == Combo.ComboMove.SLAM).findAny().get();
		SpellSlots.put(3, (KitSlot) parry);
		SpellSlots.put(4, (KitSlot) slam);
		Item three = Dungeon.quickslot.getItem(3), four = Dungeon.quickslot.getItem(4);
		boolean there = all.size() == 5 && AbilitySlot.own(hero).whole() && three instanceof AbilitySlot a && a.move == Combo.ComboMove.PARRY && four instanceof AbilitySlot b && b.move == Combo.ComboMove.SLAM;
		three.execute(hero);
		four.execute(hero);
		boolean waits = hero.buff(Combo.ParryTracker.class) == null && !four.usesTargeting && "0/4".equals(four.status());
		Mob rat = rat(row + 1);
		Combo c = Buff.affect(hero, Combo.class);
		for (int i = 0; i < 4; i++) c.hit(rat);
		SpellSlots.frame();
		boolean half = "4/6".equals(three.status()) && !four.usesTargeting;
		three.execute(hero);
		half &= hero.buff(Combo.ParryTracker.class) == null;
		for (int i = 0; i < 2; i++) c.hit(rat);
		three.execute(hero);
		boolean works = hero.buff(Combo.ParryTracker.class) != null;
		hero.subClass = HeroSubClass.NONE;
		SpellSlots.frame();
		boolean gone = Dungeon.quickslot.getItem(3) == null && Dungeon.quickslot.getItem(4) == null;
		SpellSlots.forget(3);
		SpellSlots.forget(4);
		for (Buff b2 : new ArrayList<>(hero.buffs())) if (b2 instanceof Combo || b2 instanceof Combo.ParryTracker) b2.detach();
		r.check("a gladiator's moves can lie in quickslots, charged or not", there && waits && half && works && gone, there + " " + waits + " " + half + " " + works + " " + gone);
	}

	/** Each of a monk's abilities can go into a slot or on a button by itself, and be used from there. */
	private void monkSlots() {
		open();
		hero.heroClass = HeroClass.DUELIST;
		hero.subClass = HeroSubClass.MONK;
		SpellSlots.frame();
		List<AbilitySlot> all = AbilitySlot.parts(hero);
		AbilitySlot focus = all.get(1), kick = all.get(3);
		SpellSlots.put(3, (KitSlot) focus);
		SpellSlots.put(4, (KitSlot) kick);
		Item three = Dungeon.quickslot.getItem(3), four = Dungeon.quickslot.getItem(4);
		boolean there = all.size() == 5 && three.name().equals(focus.name()) && four.name().equals(kick.name()) && !three.name().equals(four.name());
		three.execute(hero); // without any energy
		boolean waits = hero.buff(MonkEnergy.MonkAbility.Focus.FocusBuff.class) == null && "0/2".equals(three.status());
		Buff.affect(hero, MonkEnergy.class).energy = 4;
		SpellSlots.frame();
		boolean full = "4/2".equals(three.status()) && "4/4".equals(four.status());
		four.execute(hero);
		full &= Readied.is(hero);
		AbilityChoice.choosePart(hero, "EXTRA_2", focus);
		boolean on = AbilityChoice.there(hero, "EXTRA_2", focus) && !AbilityChoice.there(hero, "EXTRA_2", kick) && !AbilityChoice.own(hero, "EXTRA_2");
		ClassButton.press("EXTRA_2");
		boolean works = hero.buff(MonkEnergy.MonkAbility.Focus.FocusBuff.class) != null && (int) hero.buff(MonkEnergy.class).energy == 2;
		AbilityChoice.choose(hero, "EXTRA_2", null);
		SpellSlots.forget(3);
		SpellSlots.forget(4);
		for (Buff b : new ArrayList<>(hero.buffs())) if (b instanceof MonkEnergy || b instanceof MonkEnergy.MonkAbility.Focus.FocusBuff) b.detach();
		hero.subClass = HeroSubClass.NONE;
		hero.heroClass = HeroClass.WARRIOR;
		SpellSlots.frame();
		r.check("each of a monk's abilities can lie in a quickslot or on a button", there && waits && full && on && works, there + " " + waits + " " + full + " " + on + " " + works);
	}

	/** Weapons, armor and rings lie in quickslots. A press puts them on, and what was worn goes to the slot pressed. */
	private void gear() {
		StringBuilder bad = new StringBuilder();
		// A warrior with armor, first with what he wears in no slot, then in one.
		open();
		var slots = Dungeon.quickslot;
		var bag = hero.belongings.backpack.items;
		slots.reset();
		bag.clear();
		Item worn = new com.shatteredpixel.shatteredpixeldungeon.items.armor.ClothArmor(), other = new com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor();
		hero.belongings.armor = (com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor) worn;
		bag.add(other);
		slots.setSlot(2, other);
		put(other);
		if (hero.belongings.armor != other || slots.getItem(2) != worn || slots.contains(other)) bad.append(" armor");
		put(worn);
		if (hero.belongings.armor != worn || slots.getItem(2) != other) bad.append(" back");
		slots.setSlot(0, worn);
		put(other);
		if (hero.belongings.armor != other || slots.getItem(0) != other || slots.getItem(2) != worn) bad.append(" both");
		other.execute(hero); // it is worn, so nothing happens
		if (hero.belongings.armor != other || slots.getItem(0) != other) bad.append(" twice");
		// What is cursed stays on, and the slots stay as they are.
		other.cursed = true;
		put(worn);
		if (hero.belongings.armor != other || slots.getItem(0) != other || slots.getItem(2) != worn || !bag.contains(worn)) bad.append(" cursed: wears ").append(hero.belongings.armor).append(", slots ").append(slots.getItem(0)).append(" and ").append(slots.getItem(2)).append(", bag ").append(bag).append(", ").append(hero.buffs());
		other.cursed = false;
		// A ring goes on a free finger and stays in its slot.
		Item ring = new com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste();
		bag.add(ring);
		slots.setSlot(3, ring);
		put(ring);
		if (hero.belongings.ring != ring || slots.getItem(3) != ring || ring.defaultAction() == null) bad.append(" ring");
		((com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring) ring).doUnequip(hero, true);
		r.check("weapons, armor and rings in quickslots trade places with what is worn", bad.length() == 0, bad.toString());

		// A duelist keeps the ability of whatever she holds in its slot.
		bad.setLength(0);
		open();
		slots = Dungeon.quickslot;
		bag = hero.belongings.backpack.items;
		slots.reset();
		bag.clear();
		hero.belongings.armor = null;
		hero.heroClass = HeroClass.DUELIST;
		hero.STR = 30;
		Item mace = new Mace(), sword = new Sword(), spear = new Spear();
		hero.belongings.weapon = (MeleeWeapon) mace;
		((MeleeWeapon) mace).activate(hero);
		SpellSlots.put(0, (KitSlot) AbilitySlot.of(hero, mace));
		bag.add(sword);
		slots.setSlot(2, sword);
		put(sword);
		SpellSlots.frame();
		if (hero.belongings.weapon != sword || slots.getItem(2) != mace || !(slots.getItem(0) instanceof AbilitySlot a && a.weapon() == sword)) bad.append(" duelist");
		if (!MeleeWeapon.AC_ABILITY.equals(sword.defaultAction())) bad.append(" ability");
		// A champion is asked which hand it is for.
		hero.subClass = HeroSubClass.CHAMPION;
		hero.belongings.secondWep = (MeleeWeapon) spear;
		((MeleeWeapon) spear).activate(hero);
		SpellSlots.put(1, (KitSlot) AbilitySlot.of(hero, spear));
		List<Window> shown = new ArrayList<>();
		var before = Stage.asker;
		Stage.asker = new Stage.Asker() {
			@Override public void cell(CellSelector.Listener listener) {}
			@Override public void item(WndBag.ItemSelector selector) {}
			@Override public void window(Window window) { shown.add(window); }
		};
		try {
			for (int hand = 0; hand < 2; hand++) {
				Item was = hand == 0 ? hero.belongings.weapon : hero.belongings.secondWep, now = slots.getItem(2);
				shown.clear();
				now.execute(hero);
				if (shown.size() != 1) {
					bad.append(" asked ").append(shown.size());
					break;
				}
				Method m = shown.get(0).getClass().getDeclaredMethod("onSelect", int.class);
				m.setAccessible(true);
				m.invoke(shown.get(0), hand);
				run(1.5f);
				SpellSlots.frame();
				if ((hand == 0 ? hero.belongings.weapon : hero.belongings.secondWep) != now || slots.getItem(2) != was || !(slots.getItem(hand) instanceof AbilitySlot a && a.weapon() == now)) bad.append(" hand ").append(hand);
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		} finally {
			Stage.asker = before;
		}
		SpellSlots.forget(0);
		SpellSlots.forget(1);
		hero.belongings.secondWep = null;
		hero.belongings.weapon = null;
		hero.subClass = HeroSubClass.NONE;
		hero.heroClass = HeroClass.WARRIOR;
		bag.clear();
		slots.reset();
		SpellSlots.frame();
		r.check("a duelist's weapon from a slot takes over the slot of the ability, and the old one goes where it was", bad.length() == 0, bad.toString());
	}

	/** Uses what is in a slot, and waits until it is on. */
	private void put(Item i) {
		i.execute(hero);
		run(2.5f);
	}

	/** Holding down the second weapon makes it the first, and each stays in its slot. */
	private void trades() {
		open();
		hero.heroClass = HeroClass.DUELIST;
		hero.subClass = HeroSubClass.CHAMPION;
		hero.STR = 30;
		Rapier rapier = new Rapier();
		Dagger dagger = new Dagger();
		hero.belongings.weapon = rapier;
		hero.belongings.secondWep = dagger;
		rapier.activate(hero);
		run(1.5f);
		SpellSlots.put(3, (KitSlot) AbilitySlot.of(hero, rapier));
		SpellSlots.put(4, (KitSlot) AbilitySlot.of(hero, dagger));
		boolean none = AbilitySlot.own(hero) == null && AbilitySlot.parts(hero).isEmpty();
		boolean first = Trade.held(Dungeon.quickslot.getItem(3)); // she strikes with it already
		boolean second = Trade.held(Dungeon.quickslot.getItem(4));
		run(0.5f);
		SpellSlots.frame();
		boolean hands = hero.belongings.weapon == dagger && hero.belongings.secondWep == rapier;
		boolean stay = Dungeon.quickslot.getItem(3).image == rapier.image && Dungeon.quickslot.getItem(4).image == dagger.image;
		boolean back = Trade.held(Dungeon.quickslot.getItem(3));
		run(0.5f);
		SpellSlots.frame();
		back &= hero.belongings.weapon == rapier && Dungeon.quickslot.getItem(3).image == rapier.image && Dungeon.quickslot.getItem(4).image == dagger.image;
		SpellSlots.forget(3);
		SpellSlots.forget(4);
		hero.belongings.secondWep = null;
		hero.belongings.weapon = null;
		hero.subClass = HeroSubClass.NONE;
		hero.heroClass = HeroClass.WARRIOR;
		SpellSlots.frame();
		r.check("a champion holds down the weapon that she wants to strike with", none && !first && second && hands && stay && back, none + " " + first + " " + second + " " + hands + " " + stay + " " + back);
	}

	/** A time bubble ends by the clock, though the hero only stands there. */
	private void bubble() {
		open();
		Buff.affect(hero, Swiftthistle.TimeBubble.class).reset();
		run(4.9f);
		boolean lasts = hero.buff(Swiftthistle.TimeBubble.class) != null && RealTime.frozen();
		run(0.6f);
		boolean over = hero.buff(Swiftthistle.TimeBubble.class) == null && !RealTime.frozen();
		r.check("a time bubble lasts 7 turns of three quarters of a second, also for who stands still", lasts && over, lasts + " " + over);
	}

	/** Three steps at the usual speed for a kill, in which the enemies in sight wait. Nothing else is different. */
	private void lethalHaste() {
		// Three steps, and the enemy waits for all of them.
		int row = open();
		Rat rat = after(rat(row + 5));
		rat.paralysed = 1;
		run(1);
		com.shatteredpixel.shatteredpixeldungeon.actors.buffs.GreaterHaste haste = Buff.affect(hero, com.shatteredpixel.shatteredpixeldungeon.actors.buffs.GreaterHaste.class);
		haste.set(4);
		rat.paralysed = 0;
		rat.pos = row + 5;
		float began = RealTime.real();
		int first = rat.pos;
		StringBuilder at = new StringBuilder();
		for (int i = 0, was = hero.pos; i < 200 && hero.buff(haste.getClass()) != null; i++) {
			if (hero.curAction == null && hero.pos < row + 3 && hero.handle(row + 3)) hero.next();
			RealTime.tick();
			if (hero.pos != was) at.append(String.format(" %.2f", RealTime.real() - began));
			was = hero.pos;
		}
		float took = RealTime.real() - began;
		boolean waited = rat.pos == first && Stage.attacks(rat) == 0 && hero.pos == row + 3;
		run(2);
		boolean goes = rat.pos != first;
		r.check("after a kill with lethal haste the enemies in sight wait for three steps at the usual speed", waited && goes && took > 2.1f && took < 3.2f, waited + " " + goes + ", steps at" + at + ", over after " + took);

		// Standing still it ends after five seconds, and an enemy who comes into sight meanwhile waits as well.
		row = open();
		run(1);
		haste = Buff.affect(hero, haste.getClass());
		haste.set(4);
		began = RealTime.real();
		if (hero.handle(row + 2)) hero.next();
		run(1);
		boolean quick = hero.pos == row + 2 && !RealTime.spares(hero) && "3".equals(haste.iconTextDisplay()); // nobody about: as ever, and nothing used up
		Rat late = rat(row + 5);
		late.paralysed = 0;
		late.aggro(hero);
		late.state = late.HUNTING;
		Dungeon.observe();
		run(2.5f);
		boolean waits = late.pos == row + 5 && RealTime.spares(hero);
		while (hero.buff(haste.getClass()) != null && RealTime.real() - began < 9) RealTime.tick();
		float over = RealTime.real() - began;
		run(2);
		r.check("with nobody about it changes nothing, whoever walks in waits too, and it ends after five seconds", quick && waits && late.pos != row + 5 && over > 4.8f && over < 5.9f, quick + " " + waits + " " + (late.pos - row) + " over after " + over);

		// Striking somebody ends it.
		row = open();
		Rat near = after(rat(row + 1));
		near.paralysed = 1;
		run(1);
		haste = Buff.affect(hero, haste.getClass());
		haste.set(4);
		run(0.5f);
		boolean still = RealTime.spares(hero);
		if (hero.handle(near.pos)) hero.next();
		run(1);
		r.check("a blow ends lethal haste", still && hero.buff(haste.getClass()) == null, still + " " + (hero.buff(haste.getClass()) == null));
	}

	/** One Death Mark sets two with the talent: on the enemy it is aimed at, and on the nearest other. The next one goes for somebody else. */
	private void deathMarks() {
		int row = open();
		Mob near = rat(row + 1), next = rat(row + 2), far = rat(row + 4);
		run(0.1f);
		near.pos = row + 1;
		next.pos = row + 2;
		far.pos = row + 4;
		Dungeon.observe();
		RogueArmor armor = new RogueArmor();
		armor.charge = 100;
		hero.talents.get(3).put(Talent.DOUBLE_MARK, 1);
		boolean all = Range.fits(Range.unmarked(), near) && Range.fits(Range.unmarked(), far);
		try {
			Method m = DeathMark.class.getDeclaredMethod("activate", ClassArmor.class, Hero.class, Integer.class);
			m.setAccessible(true);
			m.invoke(new DeathMark(), armor, hero, near.pos);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		boolean two = near.buff(DeathMark.DeathMarkTracker.class) != null && next.buff(DeathMark.DeathMarkTracker.class) != null && far.buff(DeathMark.DeathMarkTracker.class) == null;
		boolean other = !Range.fits(Range.unmarked(), near) && !Range.fits(Range.unmarked(), next) && Range.fits(Range.unmarked(), far);
		Buff.affect(far, DeathMark.DeathMarkTracker.class, 5f);
		boolean again = Range.fits(Range.unmarked(), near);
		hero.talents.get(3).remove(Talent.DOUBLE_MARK);
		r.check("a second death mark goes to the nearest enemy who has none", all && two && other && again, all + " " + two + " " + other + " " + again);
	}

	/** The filter is there while a duel lasts, and gone afterwards. */
	private void veil() {
		open();
		DuelVeil.pass(0.1f);
		boolean none = !DuelVeil.on();
		Buff duel = Buff.affect(hero, Challenge.DuelParticipant.class);
		DuelVeil.pass(0.1f);
		boolean red = DuelVeil.on();
		duel.detach();
		DuelVeil.pass(0.1f);
		r.check("all is red as long as a duel lasts", none && red && !DuelVeil.on(), none + " " + red);
	}


	/** Alone, the other enemies are frozen for a duel, and not for longer than it lasts. */
	void unfreezes() {
		int row = open();
		hero.HP = hero.HT = 1000;
		Mob foe = rat(row + 1), other = rat(row + 4);
		foe.HP = foe.HT = 10_000;
		other.HP = other.HT = 10_000;
		run(2);
		other.pos = row + 4;
		foe.pos = row + 1;
		DuelCheck.activate(hero, foe.pos);
		boolean froze = other.buff(Challenge.SpectatorFreeze.class) != null;
		run(3);
		int at = other.pos;
		boolean still = at == row + 4 && other.buff(Challenge.SpectatorFreeze.class) != null;
		foe.die(hero);
		run(0.2f);
		boolean free = other.buff(Challenge.SpectatorFreeze.class) == null;
		float left = other.cooldown();
		other.paralysed = 0;
		other.aggro(hero);
		run(3);
		boolean goes = other.pos != at;
		foe = rat(row + 1);
		foe.HP = foe.HT = 10_000;
		other.pos = row + 4;
		other.paralysed = 1;
		DuelCheck.activate(hero, foe.pos);
		float waited = 0;
		while (hero.buff(Challenge.DuelParticipant.class) != null && waited < 30) {
			run(0.25f);
			waited += 0.25f;
		}
		run(0.25f);
		float over = other.cooldown();
		boolean gone = other.buff(Challenge.SpectatorFreeze.class) == null;
		r.check("alone, nobody stays frozen when a duel is over", froze && still && free && left <= 1.5f && goes && gone && over <= 1.5f, froze + " " + still + " " + free + " " + left + " " + goes + ", " + waited + " " + gone + " " + over);
	}

	/** Alone, a Sneak stops time, and the picture of the hero walks to where she goes at the next press. */
	private boolean walks() {
		Dagger dagger = new Dagger();
		hero.belongings.weapon = dagger;
		dagger.activate(hero);
		run(2);
		hero.buff(MeleeWeapon.Charger.class).charges = 2;
		CellSelector.Listener[] asked = new CellSelector.Listener[1];
		var before = Stage.asker;
		Stage.asker = new Stage.Asker() {
			@Override public void cell(CellSelector.Listener listener) { asked[0] = listener; }
			@Override public void item(WndBag.ItemSelector selector) {}
			@Override public void window(Window window) {}
		};
		dagger.execute(hero, "ABILITY");
		Stage.asker = before;
		int from = hero.pos;
		float world = RealTime.world();
		boolean active = StepAim.active() && StepAim.from(dagger);
		run(2);
		boolean still = RealTime.world() == world && hero.pos == from;
		int[] way = {1, 1, 1, 1, 1, 1, 1};
		for (int dx : way) {
			StepAim.step(dx, 0);
			hero.sprite.isMoving = false;
		}
		int to = StepAim.at();
		boolean near = to > from && to <= from + 5 && hero.pos == from && StepAim.fits(to) && !StepAim.fits(from + 6);
		near &= StepAim.landing() == to; // where she goes when the time is over
		if (asked[0] != null) asked[0].onSelect(to);
		run(2);
		boolean there = hero.pos == to && !StepAim.active() && RealTime.world() > world;
		r.check("a Sneak is aimed by walking while time stands still", active && still && near && there, active + " " + still + " " + near + " " + there + ", from " + from + " to " + to + ": " + hero.pos);
		return there;
	}

	/** The ability button of a rogue without an ability. */
	private void classItem() {
		open();
		HeroClass was = hero.heroClass;
		CloakOfShadows cloak = new CloakOfShadows();
		boolean none = !ClassButton.press() || was != HeroClass.WARRIOR;
		hero.heroClass = HeroClass.ROGUE;
		hero.belongings.artifact = cloak;
		cloak.identify();
		cloak.activate(hero);
		run(1.5f);
		boolean used = ClassButton.press();
		RealTime.tick();
		boolean hidden = hero.invisible > 0;
		run(1.5f);
		hero.spendAndNext(1); // busy: it has to wait
		RealTime.tick();
		ClassButton.press();
		boolean still = hero.invisible > 0;
		for (int i = 0; i < 80; i++) {
			RealTime.tick();
			QuickKeys.frame(RealTime.DT, n -> { if (n == QuickKeys.CLASS_ITEM) ClassButton.again(); });
		}
		r.check("the ability button uses the rogue's cloak, now or when the hero is free", none && used && hidden && still && hero.invisible == 0,
				none + " " + used + " " + hidden + " " + still + " " + hero.invisible);
		hero.belongings.artifact = null;
		hero.heroClass = was;
	}

	/** What the list of moves is told. */
	private void acts() {
		int row = open();
		Rat rat = after(rat(row + 6));
		rat.paralysed = 0;
		rat.HP = rat.HT = 1000;
		hero.HP = hero.HT = 1000;
		RealTime.takeActs();
		run(1);
		int steps = 0, hits = 0, misses = 0, bites = 0, dodged = 0, dealt = 0;
		if (hero.handle(rat.pos)) hero.next();
		int its = rat.HP;
		for (int i = 0; i < 1600; i++) {
			RealTime.tick();
			for (Acts.Act a : RealTime.takeActs()) {
				if (a.what() == Move.STEP && a.by() == rat) steps++;
				if (a.by() == hero && a.what() == Move.HIT && a.target() == rat) { hits++; dealt += a.damage(); }
				if (a.by() == hero && a.what() == Move.MISS && a.target() == rat) misses++;
				if (a.by() == rat && a.what() == Move.HIT) bites++;
				if (a.by() == rat && a.what() == Move.MISS) dodged++;
			}
		}
		r.check("steps, hits with their damage, and dodged attacks are all noted", steps > 0 && hits > 5 && misses > 0 && bites > 5 && dodged > 0 && dealt == its - rat.HP,
				steps + " steps, " + hits + " hits for " + dealt + " of " + (its - rat.HP) + ", " + misses + " missed, " + bites + " bites, " + dodged + " dodged");
		PotionOfHealing p = new PotionOfHealing();
		p.collect();
		RealTime.takeActs();
		p.execute(hero, "DRINK");
		run(1);
		List<Acts.Act> drinks = RealTime.takeActs().stream().filter(a -> a.what() == Move.DRINK).toList();
		r.check("a drink is noted once, by the name its drinker sees", drinks.size() == 1 && drinks.get(0).item().equals(new PotionOfHealing().name()), drinks.toString());
		Acts.begins(hero, p, "THROW");
		Acts.forget(hero);
		hero.rest(false);
		run(1);
		List<Move> after = RealTime.takeActs().stream().filter(a -> a.by() == hero).map(Acts.Act::what).toList();
		r.check("a throw that was called off is not noted, and waiting is", !after.contains(Move.THROW) && after.contains(Move.WAIT), after.toString());
	}

	/** A key held towards an enemy goes on to whoever takes its place, and walks on when nobody does. */
	private void heldKey() {
		StringBuilder seen = new StringBuilder();
		boolean ok = true;
		for (Difficulty d : Difficulty.values()) {
			Settings.chooseDifficulty(d);
			for (String then : new String[] {"in its place", "walks up", "nobody"}) {
				int row = open();
				hero.belongings.weapon = new Dagger();
				hero.belongings.weapon.identify();
				Rat first = after(rat(row + 1)), next = then.equals("nobody") ? null : after(rat(row + 2));
				first.HP = 1;
				HeldWay way = new HeldWay();
				int last = -1, orders = 0;
				float died = 0, now = 0;
				boolean done = false;
				for (int i = 0; i < 480 && !done; i++) {
					int front = hero.pos + 1;
					// What the original does every frame while a key is down.
					if (hero.ready) {
						if (last >= 0 && way.changed(last)) last = -1;
						if (last != front) {
							last = front;
							way.ordered(front);
							orders++;
							if (hero.handle(front)) hero.next();
						}
					}
					RealTime.tick();
					now = RealTime.real();
					if (died == 0 && !first.isAlive()) {
						died = now;
						if (next != null) next.paralysed = 0;
						if (then.equals("in its place")) next.pos = row + 1;
					}
					done = next == null ? hero.pos > row : next.HP < next.HT;
				}
				ok &= done && died > 0 && now - died < 6 && orders <= 5;
				seen.append(String.format("%s, %s: %s after %.2f s with %d orders; ", d, then, done, now - died, orders));
			}
		}
		Settings.chooseDifficulty(Difficulty.NORMAL);
		r.check("a held key goes on to the next enemy, or walks on", ok, seen.toString());
	}

	/** Being hit does not stop a held key: neither before the step has begun, nor when the hero has forgotten it. */
	private void heldThrough() {
		int row = open();
		hero.handle(row + 1);
		hero.interrupt(); // the blow comes before the step has begun
		boolean kept = hero.curAction != null;
		hero.curAction = null;
		hero.handle(row + 4);
		hero.interrupt();
		boolean far = hero.curAction == null; // a long walk still ends, as in the original
		HeldWay way = new HeldWay();
		int last = -1, forgotten = 0;
		for (int i = 0; i < 900 && hero.pos < row + 5; i++) {
			int front = hero.pos + 1;
			if (hero.ready) {
				if (last >= 0 && (way.changed(last) || way.lost(last))) last = -1;
				if (last != front) {
					last = front;
					way.ordered(front);
					if (hero.handle(front)) hero.next();
					if (forgotten < 3 && hero.pos == row + forgotten) {
						hero.curAction = null;
						forgotten++;
					}
				}
			}
			RealTime.tick();
		}
		r.check("a held key goes on after a hit", kept && far && forgotten == 3 && hero.pos == row + 5, "kept " + kept + ", long walk ended " + far + ", forgotten " + forgotten + ", got " + (hero.pos - row) + " of 5");

		row = open();
		Rat rat = after(rat(row + level.width() + 1));
		way = new HeldWay();
		way.ordered(rat.pos);
		run(1);
		boolean once = !way.lost(rat.pos);
		r.check("but a key held against somebody still gives its order once", once, "" + once);
	}

	/** As in the original: whoever is struck strikes back in the same turn, and a hero who only walks off is not hit. */
	private void hitAndRun() {
		int hits = 0, blows = 0, unanswered = 0, chased = 0;
		for (int n = 0; n < 12; n++) {
			int row = open();
			hero.belongings.weapon = new Dagger();
			hero.belongings.weapon.identify();
			hero.pos = row + 4;
			Dungeon.observe();
			Rat rat = rat(row + 5);
			rat.aggro(hero);
			rat.state = rat.HUNTING;
			run(0.3f + n / 13f);
			if (Beat.phase(RealTime.world()) < 0.3f) run(0.3f); // the turn that has just begun is lost to the stun
			rat.paralysed = 0;
			for (int back = 0; back < 4; back++) {
				int before = Stage.attacks(hero), its = Stage.attacks(rat), at = hero.pos;
				if (hero.handle(rat.pos)) hero.next();
				for (int t = 0; t < 120 && Stage.attacks(hero) == before; t++) RealTime.tick();
				if (hero.handle(at - 1)) NextInput.begin(hero); // away at once
				for (int t = 0; t < 120 && hero.pos == at; t++) RealTime.tick();
				hits += Stage.attacks(hero) - before;
				blows += Stage.attacks(rat) - its;
				if (Stage.attacks(rat) == its) unanswered++;
				for (int t = 0; t < 120 && !level.adjacent(rat.pos, hero.pos); t++) RealTime.tick();
			}
			// From here on only walking: back to the start, past nobody.
			rat.pos = row + 1;
			hero.pos = row + 2;
			hero.curAction = null; // the last step was for where they stood before
			run(1.5f);
			for (int to = row + 3; to <= row + 5; to++) {
				if (hero.handle(to)) NextInput.begin(hero);
				for (int t = 0; t < 200 && hero.pos != to; t++) RealTime.tick();
				if (to == row + 3) chased -= Stage.attacks(rat); // it may strike before the first step
			}
			chased += Stage.attacks(rat);
		}
		r.check("an enemy that is struck strikes back before the hero can step away", hits >= 48 && unanswered == 0 && blows <= hits + 12, hits + " hits, " + blows + " blows back, " + unanswered + " without an answer");
		r.check("a hero who only walks away is not hit on the way", chased == 0, chased + " blows in 12 walks");
	}

	/** The tile the hero walks to is marked, and an enemy they attack, wherever that one goes. */
	private void marks() {
		int row = open();
		hero.pos = row;
		Dungeon.observe();
		Rat rat = rat(row + 5);
		Dungeon.observe();
		hero.handle(row + 3);
		WalkMark.to(row + 3);
		int walk = WalkMark.marked();
		hero.handle(rat.pos);
		WalkMark.to(rat.pos);
		int attack = WalkMark.marked();
		rat.pos = row + 4;
		int follows = WalkMark.marked();
		hero.curAction = null;
		int off = WalkMark.marked();
		WalkMark.to(row + 3);
		WalkMark.struck(rat.pos);
		int blow = WalkMark.marked();
		WalkMark.to(hero.pos);
		r.check("the tile walked to and the enemy attacked are marked", walk == row + 3 && attack == row + 5 && follows == row + 4 && off == -1 && blow == row + 4 && WalkMark.marked() == -1,
				row + ": " + walk + " " + attack + " " + follows + " " + off + " " + blow);
	}

	// ---- the stage

	private TurnMeter turn() { return ((RtHero) hero).spdcoop$turn(); }

	private void walk(int cell, float seconds) {
		if (hero.handle(cell)) hero.next();
		run(seconds);
	}

	/** Opens a floor with no monsters and puts the hero at the left of six plain cells in a line. */
	private int open() {
		hero = floors.open(3);
		hero.HP = hero.HT = 100_000;
		level = Dungeon.level;
		for (Mob m : new ArrayList<>(level.mobs)) Actor.remove(m);
		level.mobs.clear();
		for (int c = 0; c < level.length(); c++) {
			boolean ok = true;
			for (int x = 0; x <= 5 && ok; x++) ok = plain(c + x);
			if (!ok) continue;
			hero.pos = c;
			RealTime.start(true);
			run(0.3f);
			return c;
		}
		throw new IllegalStateException("no open floor");
	}

	private boolean plain(int c) {
		return c > 0 && c < level.length() && level.insideMap(c) && level.passable[c] && !level.avoid[c] && !level.losBlocking[c]
				&& level.map[c] != Terrain.DOOR && level.heaps.get(c) == null
				&& level.plants.get(c) == null && level.traps.get(c) == null && level.getTransition(c) == null;
	}

	private Rat rat(int cell) {
		Rat rat = new Rat();
		rat.HP = rat.HT = 10_000;
		rat.pos = cell;
		rat.paralysed = 1;
		level.mobs.add(rat);
		Stage.dress(rat);
		Actor.add(rat);
		return rat;
	}

	/** Makes it hunt the hero. It stays where it is. */
	private Rat after(Rat rat) {
		rat.aggro(hero);
		rat.state = rat.HUNTING;
		run(0.5f); // an enemy coming into view interrupts the hero
		return rat;
	}

	private static void run(float seconds) {
		for (int i = 0, n = Math.round(seconds / RealTime.DT); i < n; i++) RealTime.tick();
	}
}
