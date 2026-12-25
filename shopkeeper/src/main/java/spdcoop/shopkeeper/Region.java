package spdcoop.shopkeeper;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.MobSpawner;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Wraith;
import com.watabou.utils.Random;
import com.watabou.utils.Reflection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import spdcoop.shopkeeper.mixin.BaseSpeedAccess;

/**
 * The best of everything that can spawn on the four ordinary floors of one dungeon region.
 *
 * <p>Nothing here is a copied table. The creatures come from the game's own spawn rotation and
 * the numbers from the creatures themselves, so a balance change in either is picked up.
 */
public final class Region {
	/** Enough draws that even a 1 in 50 rare variant is missed about once in 10^17 tries. */
	private static final int DRAWS = 2000;
	/** Enough rolls to rank creatures by the highest value they can roll. */
	private static final int ROLLS = 4000;
	private static final Map<Integer, Region> CACHE = new HashMap<>();

	public final int firstFloor;
	public final List<Mob> creatures;
	public final int health, accuracy, dodge, exp, maxLevel;
	public final float speed;
	/** The creatures whose damage and armor rolls the shopkeeper borrows. */
	public final Mob strongest, toughest;
	public final List<Spell> spells;

	/** The region a floor belongs to. Floor 20's shop counts as floors 16 to 19. */
	public static synchronized Region of(int depth) {
		int first = (Math.max(1, depth) - 1) / 5 * 5 + 1;
		return CACHE.computeIfAbsent(first, Region::new);
	}

	private Region(int first) {
		firstFloor = first;
		// Our own dice: the draws below must not disturb the run's seeded ones.
		Random.pushGenerator(first);
		try {
			Set<Class<? extends Mob>> kinds = new LinkedHashSet<>();
			for (int floor = first; floor < first + 4; floor++)
				for (int i = 0; i < DRAWS; i++) kinds.addAll(MobSpawner.getMobRotation(floor));
			creatures = new ArrayList<>();
			for (Class<? extends Mob> k : kinds) creatures.add(Reflection.newInstance(k));

			health = max(m -> m.HT);
			accuracy = max(m -> m.attackSkill(null));
			exp = max(m -> m.EXP);
			maxLevel = max(m -> m.maxLvl);
			// Wraiths are all but untouchable. None are in the spawn rotation today; keep it that way here.
			dodge = max(m -> m instanceof Wraith ? 0 : m.defenseSkill);
			// Not speed(): that asks the hero, and a saved floor may be read before there is one.
			speed = (float) creatures.stream().mapToDouble(m -> ((BaseSpeedAccess) m).spdcoop$baseSpeed()).max().orElse(1);
			strongest = highestRoller(Mob::damageRoll);
			toughest = highestRoller(Mob::drRoll);
		} finally {
			Random.popGenerator();
		}
		spells = Spell.knownBy(creatures);
	}

	private int max(ToIntFunction<Mob> stat) {
		return creatures.stream().mapToInt(stat).max().orElse(1);
	}

	/** The creature with the highest possible roll, and of those the best average. */
	private Mob highestRoller(ToIntFunction<Mob> roll) {
		Mob best = null;
		int bestTop = -1;
		long bestSum = -1;
		for (Mob m : creatures) {
			int top = 0;
			long sum = 0;
			for (int i = 0; i < ROLLS; i++) {
				int r = roll.applyAsInt(m);
				top = Math.max(top, r);
				sum += r;
			}
			if (top > bestTop || top == bestTop && sum > bestSum) {
				best = m;
				bestTop = top;
				bestSum = sum;
			}
		}
		return best;
	}
}
