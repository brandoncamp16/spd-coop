package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.watabou.utils.Bundle;
import com.watabou.utils.Random;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import spdcoop.realtime.RealTime;

/**
 * What a floor of a public dungeon gets back, in the online version's numbers. Every five seconds a few new things
 * lie about, until there are as many as when the floor was made. Twenty seconds after somebody opens a chest there
 * is another, with its key if it needs one. {@link GameServer} brings the bosses back.
 *
 * <p>Only while somebody is on the floor, only on ordinary floors, and only with {@link Rules#open}.
 */
final class Refill {
	private static final float WAVE = 5, CHEST = 20;
	/** New things in one wave, and one more for each player on the floor. */
	private static final int THINGS = 2;
	private static final int MOST_IN_CHEST = 3;
	private static final String STOCK = "stock", CHESTS = "looted";

	private static final class Looted {
		final Heap.Type type;
		float left = CHEST;

		Looted(Heap.Type type) { this.type = type; }
	}

	/** How many things lay here when the floor was made. */
	private int stock;
	private float next = WAVE;
	private final List<Looted> looted = new ArrayList<>();

	Refill(Level level) { stock = lying(level); }

	/** A shop's goods are not for finding. A chest counts as one, whatever is in it. */
	private static int lying(Level level) {
		int n = 0;
		for (Heap h : level.heaps.valueList()) if (h.type != Heap.Type.FOR_SALE) n++;
		return n;
	}

	void store(Bundle b) {
		b.put(STOCK, stock);
		String[] types = new String[looted.size()];
		for (int i = 0; i < types.length; i++) types[i] = looted.get(i).type.name();
		b.put(CHESTS, types);
	}

	void restore(Bundle b) {
		if (!b.contains(STOCK)) return; // saved before there were public dungeons: as many as lie there now
		stock = b.getInt(STOCK);
		for (String type : b.getStringArray(CHESTS)) looted.add(new Looted(Heap.Type.valueOf(type)));
	}

	/** Somebody has opened this kind of heap here. */
	void looted(Heap.Type type) {
		if (type == Heap.Type.CHEST || type == Heap.Type.LOCKED_CHEST || type == Heap.Type.CRYSTAL_CHEST) looted.add(new Looted(type));
	}

	/** One step of the floor, which is current. */
	void step(Level level, int players) {
		if (Dungeon.branch != 0 || Dungeon.bossLevel() || !(level instanceof RegularLevel)) return;
		next -= RealTime.DT;
		if (next <= 0) {
			next = WAVE;
			for (int n = Math.min(stock - lying(level), THINGS + players); n > 0; n--) PartyLoot.lay(level, Refill::thing, 1);
		}
		for (Iterator<Looted> all = looted.iterator(); all.hasNext(); ) {
			Looted l = all.next();
			l.left -= RealTime.DT;
			if (l.left > 0) continue;
			all.remove();
			chest(level, l.type);
		}
	}

	private static void chest(Level level, Heap.Type type) {
		int cell = PartyLoot.room(level);
		if (cell < 0) return;
		Heap heap = null;
		for (int n = Random.IntRange(1, MOST_IN_CHEST); n > 0; n--) heap = level.drop(thing(), cell);
		heap.type = type;
		if (type == Heap.Type.LOCKED_CHEST) PartyLoot.lay(level, () -> new GoldenKey(Dungeon.depth), 1);
		else if (type == Heap.Type.CRYSTAL_CHEST) PartyLoot.lay(level, () -> new CrystalKey(Dungeon.depth), 1);
	}

	/** Any common thing. Strength and upgrades never come back, and the game's own supply of kinds is left alone. */
	private static Item thing() {
		float roll = Random.Float();
		if (roll < 0.15f) return Generator.randomArmor(Dungeon.depth / 5);
		if (roll < 0.22f) return Generator.randomMissile(Dungeon.depth / 5, true);
		return Generator.randomUsingDefaults(roll < 0.50f ? Generator.Category.POTION : roll < 0.78f ? Generator.Category.SCROLL
				: roll < 0.92f ? Generator.Category.STONE : Generator.Category.FOOD);
	}
}
