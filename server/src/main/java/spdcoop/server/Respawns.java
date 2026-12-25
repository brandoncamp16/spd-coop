package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import java.util.HashSet;
import java.util.Set;
import spdcoop.server.headless.Stage;

/**
 * How soon enemies come back. Alone it is the game's own 50 turns. As soon as two heroes play it is the online
 * version's 2.5 turns and 0.15 more for each floor down, still only up to the number the floor has room for.
 * Whatever makes the game's own time shorter, such as the dark or carrying the Amulet, makes this one shorter too.
 */
public final class Respawns {
	/** Turns, and more of them for each floor. */
	private static final float BASE = 2.5f, FLOOR = 0.15f;
	/** The game's own time. */
	private static final float USUAL = 50;
	/** What a public dungeon takes of that. */
	private static final float OPEN = 0.75f;
	/** Even with nobody left on the first floor after the Amulet, there is a moment between two of them. */
	private static final float LEAST = 0.5f;
	/** Enemies on the first floor of a public dungeon, where there are none to come back in the game itself. */
	private static final int FIRST_FLOOR = 8;

	private Respawns() {}

	/** Whether one is being made because it is time to. */
	private static boolean due;

	private static boolean quick() {
		return Stage.playing != null && Dungeon.branch == 0 && (Rules.now().open() || Rules.now().fast() && Stage.playing.getAsInt() > 1);
	}

	/** Turns until the next one, where the game itself says {@code usual}. */
	public static float cooldown(float usual) {
		if (!quick()) return usual;
		float share = (BASE + FLOOR * Dungeon.depth) / USUAL * (Rules.now().open() ? OPEN : 1);
		return Math.max(LEAST, usual * share);
	}

	/** How many the floor has room for, where the game itself says {@code usual}. */
	public static int limit(int usual) {
		return usual == 0 && Dungeon.depth == 1 && Rules.now().open() && quick() ? FIRST_FLOOR : usual;
	}

	/** Makes the next one. Those that come so quickly are asleep, or nobody would ever get to rest. */
	public static boolean spawn(Level level, int far) {
		Set<Mob> before = new HashSet<>(level.mobs);
		due = true;
		boolean made;
		try {
			made = level.spawnMob(far);
		} finally {
			due = false;
		}
		if (made && quick() && !Statistics.amuletObtained) {
			for (Mob m : level.mobs) if (!before.contains(m) && m.state == m.WANDERING) m.state = m.SLEEPING;
		}
		return made;
	}

	/** The game keeps new ones away from one hero. This says whether another would see it appear. */
	public static boolean seen(int cell) {
		if (!due || Stage.party == null || cell < 0) return false;
		for (Hero h : Stage.party.get()) {
			if (h.isAlive() && h.fieldOfView != null && cell < h.fieldOfView.length && h.fieldOfView[cell]) return true;
		}
		return false;
	}
}
