package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.ImpShopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.watabou.utils.Bundle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import spdcoop.server.headless.Stage;
import spdcoop.shopkeeper.AngryShopkeeper;
import spdcoop.shopkeeper.Guard;
import spdcoop.shopkeeper.GuardOwner;
import spdcoop.shopkeeper.Provoke;
import spdcoop.shopkeeper.Region;
import spdcoop.shopkeeper.Spell;

/** The killable shopkeeper on the real rules: stats, fighting pattern, loot and saves. */
final class ShopkeeperCheck {
	interface Report { void check(String name, boolean ok, String detail); }
	/** Makes a floor with one hero on it and starts the clock. */
	interface Floors { Hero open(int depth); }

	private ShopkeeperCheck() {}

	static void run(Report r, Floors floors, Runnable tick) {
		beforeTheHero(r);
		for (int depth : new int[] {6, 11, 16, 20}) stats(r, floors, depth);
		warning(r, floors);
		pattern(r, floors, tick, 6);
		pattern(r, floors, tick, 11);
		pattern(r, floors, tick, 16);
		melee(r, floors, tick);
		win(r, floors, tick);
		for (int depth : new int[] {6, 11, 16}) guards(r, floors, tick, depth);
		save(r, floors);
	}

	/** A server reads the floors of a saved run first. Has to come before anything else asks for a region. */
	private static void beforeTheHero(Report r) {
		Hero hero = Dungeon.hero;
		Dungeon.hero = null;
		String wrong = "";
		try {
			for (int depth : new int[] {1, 6, 11, 16, 21}) new AngryShopkeeper(depth, false);
		} catch (RuntimeException e) {
			wrong = e.toString();
		} finally {
			Dungeon.hero = hero;
		}
		r.check("an angry shopkeeper is read before any hero", wrong.isEmpty(), wrong);
	}

	private static void stats(Report r, Floors floors, int depth) {
		floors.open(depth);
		Region g = Region.of(depth);
		AngryShopkeeper k = new AngryShopkeeper(depth, depth == 20);
		int hp = 0, acc = 0, dodge = 0;
		float speed = 0;
		List<String> names = new ArrayList<>();
		for (Mob m : g.creatures) {
			hp = Math.max(hp, m.HT);
			acc = Math.max(acc, m.attackSkill(null));
			dodge = Math.max(dodge, m.defenseSkill);
			speed = Math.max(speed, m.speed());
			names.add(m.getClass().getSimpleName());
		}
		r.check("floor " + depth + " shopkeeper has his region's best stats",
				k.HT == hp && k.HP == hp && k.attackSkill(null) == acc && k.defenseSkill == dodge && k.speed() == speed
						&& g.firstFloor == (depth == 20 ? 16 : depth) && !g.spells.isEmpty(),
				"HP " + k.HT + ", accuracy " + acc + ", dodge " + dodge + ", speed " + speed + ", hits like " + g.strongest.getClass().getSimpleName()
						+ ", armor like " + g.toughest.getClass().getSimpleName() + ", casts " + g.spells + "; from " + names);
	}

	/** Harm once: a warning. Harm again: a fight, with the goods still on the shelves. */
	private static void warning(Report r, Floors floors) {
		Hero hero = floors.open(6);
		Shopkeeper keeper = keeper();
		int goods = goods(Heap.Type.FOR_SALE);
		Dungeon.level.heroFOV[keeper.pos] = true;
		keeper.damage(1, hero);
		boolean warned = Dungeon.level.mobs.contains(keeper);
		Bundle b = new Bundle(); // his own counter is private, but a save can move it on a turn
		keeper.storeInBundle(b);
		b.put(Shopkeeper.TURNS_SINCE_HARMED, 1);
		keeper.restoreFromBundle(b);
		keeper.damage(1, hero);
		AngryShopkeeper angry = angry();
		r.check("a shopkeeper warns once, then fights", warned && angry != null && !Dungeon.level.mobs.contains(keeper)
				&& goods > 0 && goods(Heap.Type.FOR_SALE) == goods, goods + " goods for sale");
	}

	/** In sight but out of reach he casts and steps in turn, one cell at a time. */
	private static void pattern(Report r, Floors floors, Runnable tick, int depth) {
		Hero hero = floors.open(depth);
		hero.lvl = 30; // some debuffs recalculate his health from his level; one bolt must not kill him
		clearMobs();
		int[] ends = lane(8);
		if (ends == null) {
			r.check("floor " + depth + " has room to test the pattern", false, "no straight lane");
			return;
		}
		StringBuilder log = new StringBuilder();
		Set<Object> used = new HashSet<>();
		Object lastSpell = null;
		int repeats = 0, jumps = 0;
		for (int round = 0; round < 40; round++) {
			clearMobs();
			hero.pos = ends[1];
			hero.HP = hero.HT = 100_000;
			Dungeon.observe();
			AngryShopkeeper k = put(depth, ends[0], hero);
			StringBuilder one = new StringBuilder();
			int pos = k.pos, casts = k.casts();
			for (int i = 0; i < 40 * 40 && !Dungeon.level.adjacent(k.pos, hero.pos); i++) {
				hero.HP = hero.HT = 100_000;
				tick.run();
				if (k.casts() != casts) {
					casts = k.casts();
					one.append('C');
					used.add(k.lastSpell());
					// With a summon alive the rest may be a single spell, so only summon-free regions count.
					if (k.region().spells.stream().noneMatch(Spell::summons) && k.lastSpell() == lastSpell) repeats++;
					lastSpell = k.lastSpell();
				}
				if (k.pos != pos) {
					if (!Dungeon.level.adjacent(k.pos, pos)) jumps++;
					pos = k.pos;
					one.append('m');
				}
			}
			log.append(one).append(' ');
			lastSpell = null;
		}
		boolean alternates = !log.toString().contains("CC") && !log.toString().contains("mm") && log.toString().contains("CmCm");
		r.check("floor " + depth + " shopkeeper casts and steps in turn", alternates && jumps == 0, log.substring(0, Math.min(60, log.length())));
		r.check("floor " + depth + " shopkeeper uses all his spells, never one twice running", used.size() == Region.of(depth).spells.size() && repeats == 0,
				used + ", " + repeats + " repeats");
	}

	private static void melee(Report r, Floors floors, Runnable tick) {
		Hero hero = floors.open(6);
		clearMobs();
		int[] ends = lane(4);
		hero.pos = ends[1];
		hero.HP = hero.HT = 100_000;
		AngryShopkeeper k = put(6, ends[2], hero);
		int damage = 0;
		for (int i = 0; i < 40 * 30; i++) {
			hero.HP = hero.HT = 100_000;
			tick.run();
			damage += Math.max(0, 100_000 - hero.HP);
		}
		r.check("beside the hero he only uses his fists", k.casts() == 0 && Stage.attacks(k) >= 5 && damage > 0,
				Stage.attacks(k) + " punches, " + k.casts() + " spells in 30 s, " + damage + " damage");
	}

	private static void win(Report r, Floors floors, Runnable tick) {
		Hero hero = floors.open(6);
		Shopkeeper keeper = keeper();
		int goods = goods(Heap.Type.FOR_SALE), loose = goods(Heap.Type.HEAP);
		Food sold = new Food();
		keeper.buybackItems.add(sold);
		AngryShopkeeper k = Provoke.start(keeper);
		k.damage(k.HP * 10, hero);
		boolean returned = false;
		for (Heap h : Dungeon.level.heaps.valueList()) returned |= h.items.contains(sold);
		r.check("killing him frees every item, bought-back goods too", !k.isAlive() && goods > 0 && goods(Heap.Type.FOR_SALE) == 0
				&& goods(Heap.Type.HEAP) >= loose + goods && returned, goods + " items freed");
		for (int i = 0; i < 40; i++) tick.run();
	}

	/** Monsters in the shop die in one blow each; he shouts once per visit and goes back to his post. */
	private static void guards(Report r, Floors floors, Runnable tick, int depth) {
		Hero hero = floors.open(depth);
		Shopkeeper keeper = null;
		for (Mob m : Dungeon.level.mobs) if (m instanceof Shopkeeper s) keeper = s;
		if (keeper == null) {
			r.check("floor " + depth + " has a shop", false, "none on this seed");
			return;
		}
		for (Mob m : new ArrayList<>(Dungeon.level.mobs)) {
			if (m == keeper) continue;
			Actor.remove(m);
			Dungeon.level.mobs.remove(m);
		}
		hero.lvl = 30;
		Guard guard = ((GuardOwner) keeper).spdcoop$guard();
		int post = keeper.pos;
		List<Integer> cells = new ArrayList<>();
		for (int c = 0; c < Dungeon.level.length(); c++) {
			if (((RegularLevel) Dungeon.level).room(c) instanceof ShopRoom && Dungeon.level.passable[c]
					&& Dungeon.level.distance(c, post) >= 2) cells.add(c);
		}
		play(tick, hero, 5, () -> false);
		boolean calm = keeper.pos == post && guard.shouts() == 0;

		// One of everything that spawns here, one at a time.
		int alone = 0, home = 0;
		List<Mob> kinds = Region.of(depth).creatures;
		for (Mob kind : kinds) {
			Mob m = enter(kind.getClass(), cells.get(alone % cells.size()), hero);
			int before = guard.shouts();
			Shopkeeper k = keeper;
			play(tick, hero, 15, () -> !Dungeon.level.mobs.contains(m));
			boolean dead = !Dungeon.level.mobs.contains(m) && guard.shouts() == before + 1;
			play(tick, hero, 15, () -> k.pos == post);
			alone += dead ? 1 : 0;
			home += keeper.pos == post ? 1 : 0;
			clearIntruders(keeper);
		}
		r.check("floor " + depth + " shopkeeper kills any intruder in one blow and shouts once", calm && alone == kinds.size(), alone + "/" + kinds.size());
		r.check("floor " + depth + " shopkeeper goes back to his post", home == kinds.size(), home + "/" + kinds.size());

		// Two together: one shout, and both die before he heads back.
		int before = guard.shouts();
		Mob a = enter(Rat.class, cells.get(0), hero), b = enter(Rat.class, cells.get(cells.size() - 1), hero);
		Shopkeeper k = keeper;
		play(tick, hero, 30, () -> !Dungeon.level.mobs.contains(a) && !Dungeon.level.mobs.contains(b));

		boolean both = !Dungeon.level.mobs.contains(a) && !Dungeon.level.mobs.contains(b);
		play(tick, hero, 15, () -> k.pos == post);
		r.check("floor " + depth + ": two intruders, one shout, both dead, then home", both && guard.shouts() == before + 1 && keeper.pos == post,
				(guard.shouts() - before) + " shouts");

		// Monsters cannot hurt him or make him blame the hero; the hero still can.
		for (int i = 0; i < 5; i++) {
			keeper.damage(50, new Rat());
			play(tick, hero, 3, () -> false);
		}
		boolean unhurt = Dungeon.level.mobs.contains(keeper) && keeper.isAlive() && angry() == null;
		play(tick, hero, 25, () -> false);
		Dungeon.level.heroFOV[keeper.pos] = true;
		keeper.damage(1, hero);
		play(tick, hero, 5, () -> false);
		Dungeon.level.heroFOV[keeper.pos] = true;
		keeper.damage(1, hero);
		r.check("floor " + depth + " shopkeeper shrugs off monsters but not the hero", unhurt && angry() != null, "");
	}

	private static void play(Runnable tick, Hero hero, int seconds, java.util.function.BooleanSupplier until) {
		for (int i = 0; i < 40 * seconds && !until.getAsBoolean(); i++) {
			hero.HP = hero.HT = 100_000;
			tick.run();
		}
	}

	private static Mob enter(Class<? extends Mob> kind, int cell, Hero hero) {
		Mob m = com.watabou.utils.Reflection.newInstance(kind);
		m.pos = cell;
		Dungeon.level.mobs.add(m);
		Stage.dress(m);
		Actor.add(m);
		m.state = m.PASSIVE; // stays put, so the count of visits is exact
		return m;
	}

	private static void clearIntruders(Shopkeeper keeper) {
		for (Mob m : new ArrayList<>(Dungeon.level.mobs)) {
			if (m == keeper) continue;
			Actor.remove(m);
			Dungeon.level.mobs.remove(m);
		}
	}

	private static void save(Report r, Floors floors) {
		Hero hero = floors.open(16);
		clearMobs();
		int[] ends = lane(4);
		AngryShopkeeper k = put(16, ends[0], hero);
		k.stock.add(new Food());
		k.HP = 50;
		Bundle b = new Bundle();
		b.put("k", k);
		AngryShopkeeper back = (AngryShopkeeper) b.get("k");
		r.check("a fight survives saving and loading", back.HP == 50 && back.HT == k.HT && back.pos == k.pos && back.stock.size() == 1
				&& back.defenseSkill == k.defenseSkill && back.speed() == k.speed() && back.state == back.HUNTING, "HP " + back.HP + "/" + back.HT);
	}

	// ---- helpers ----

	/** The floor's shopkeeper; one is placed with goods if this seed's floor has no shop. */
	private static Shopkeeper keeper() {
		for (Mob m : Dungeon.level.mobs) if (m instanceof Shopkeeper s && !(m instanceof ImpShopkeeper)) return s;
		int[] ends = lane(4);
		Shopkeeper s = new Shopkeeper();
		s.pos = ends[0];
		Dungeon.level.mobs.add(s);
		Stage.dress(s);
		Actor.add(s);
		Dungeon.level.drop(new Food(), ends[2]).type = Heap.Type.FOR_SALE;
		return s;
	}

	private static AngryShopkeeper angry() {
		for (Mob m : Dungeon.level.mobs) if (m instanceof AngryShopkeeper a) return a;
		return null;
	}

	private static int goods(Heap.Type type) {
		int n = 0;
		for (Heap h : Dungeon.level.heaps.valueList()) if (h.type == type) n++;
		return n;
	}

	private static AngryShopkeeper put(int depth, int cell, Char foe) {
		AngryShopkeeper k = new AngryShopkeeper(depth, false);
		k.pos = cell;
		Dungeon.level.mobs.add(k);
		Stage.dress(k);
		Actor.add(k);
		k.aggro(foe);
		return k;
	}

	private static void clearMobs() {
		for (Mob m : new ArrayList<>(Dungeon.level.mobs)) Actor.remove(m);
		Dungeon.level.mobs.clear();
	}

	/** Two cells {@code steps} apart with open floor between and around; third is beside the second. */
	private static int[] lane(int steps) {
		Level l = Dungeon.level;
		for (int len = steps; len >= 3; len--) {
			for (int c = 0; c < l.length(); c++) {
				for (int way : new int[] {1, l.width()}) {
					boolean ok = true;
					for (int i = 0; i <= len && ok; i++) {
						int at = c + way * i;
						ok = l.insideMap(at) && l.passable[at] && !l.avoid[at] && l.traps.get(at) == null && l.findMob(at) == null
								&& (l.map[at] == com.shatteredpixel.shatteredpixeldungeon.levels.Terrain.EMPTY || l.map[at] == com.shatteredpixel.shatteredpixeldungeon.levels.Terrain.EMPTY_SP
								|| l.map[at] == com.shatteredpixel.shatteredpixeldungeon.levels.Terrain.EMPTY_DECO);
					}
					int far = c + way * len;
					if (ok && l.distance(c, far) == len && new Ballistica(c, far, Ballistica.MAGIC_BOLT).collisionPos == far)
						return new int[] {c, far, far - way};
				}
			}
		}
		return null;
	}
}
