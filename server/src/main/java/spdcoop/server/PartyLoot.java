package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.Random;
import java.util.function.Supplier;
import spdcoop.server.headless.mixin.DropCellAccess;

/**
 * How potions and scrolls grow in number with the party: as many as in solo play for one living
 * hero, and half as many again for each one more, up to three times as many for five. What keeps
 * heroes going, which is food and healing potions, grows faster than the party, so that everybody
 * finds more of it than alone. Gear and gold never grow. {@code docs/01-gameplay.md} explains the rule, and where it differs between
 * what enemies drop and what lies on a floor.
 */
public final class PartyLoot {
	/** Heroes past this many add nothing. */
	private static final int MOST = 5;
	/** What each hero past the first adds, as a share of what solo play gives. */
	private static final float STEP = 0.5f;
	/** The same for food and healing: a share for that hero, and a quarter more for the party to split. */
	private static final float NEED = 1.25f;
	/** Keeps a floor's extras apart from the numbers the floor itself was made with. */
	private static final long SALT = 0x5041525459L;

	private PartyLoot() {}

	/** How many to add to {@code usual} potions or scrolls. A half left over is an even chance of one more. */
	public static int extra(int usual, int living) { return extra(usual, living, STEP); }

	/** How many to add to {@code usual} of this item, which may be one that nobody can do without. */
	public static int extra(Item kind, int usual, int living) { return extra(usual, living, needed(kind) ? NEED : STEP); }

	private static boolean needed(Item i) { return i instanceof Food || i instanceof PotionOfHealing; }

	/** Whether there is more of this for a party at all. */
	public static boolean grows(Item i) { return i instanceof Potion || i instanceof Scroll || i instanceof Food; }

	private static int extra(int usual, int living, float step) {
		float more = usual * step * (Math.max(1, Math.min(MOST, living)) - 1);
		int sure = (int) more;
		return more > sure && Random.Float() < more - sure ? sure + 1 : sure;
	}

	/**
	 * Lays the party's share on a floor the game has just made. The floor itself stays exactly as
	 * solo play has it for this seed. The extras are of any common kind, so never strength or
	 * upgrading, and leave the game's own supply of kinds alone, so later floors do not change either.
	 * Quest areas are left as they are, and boss floors have nothing to grow.
	 */
	static void stock(Level level, int living) {
		if (living <= 1 || Dungeon.branch != 0 || !(level instanceof RegularLevel)) return;
		int potions = 0, scrolls = 0, food = 0, healing = 0;
		for (Heap heap : level.heaps.valueList()) {
			// Everybody needs these, so they count wherever they are. What a shop sells is not a find.
			if (heap.type != Heap.Type.FOR_SALE) for (Item i : heap.items) {
				if (i instanceof Food) food += i.quantity();
				else if (i instanceof PotionOfHealing) healing += i.quantity();
			}
			// As in the online version: what a chest or a skeleton hides does not count.
			if (heap.type != Heap.Type.HEAP && heap.type != Heap.Type.FOR_SALE) continue;
			for (Item i : heap.items) {
				if (i instanceof PotionOfHealing && heap.type == Heap.Type.HEAP) continue; // counted above
				if (i instanceof Potion) potions += i.quantity();
				else if (i instanceof Scroll) scrolls += i.quantity();
			}
		}
		Random.pushGenerator(Dungeon.seedCurDepth() ^ SALT);
		try {
			lay(level, () -> Generator.randomUsingDefaults(Generator.Category.POTION), extra(potions, living));
			lay(level, () -> Generator.randomUsingDefaults(Generator.Category.SCROLL), extra(scrolls, living));
			lay(level, () -> Generator.randomUsingDefaults(Generator.Category.FOOD), extra(food, living, NEED));
			lay(level, PotionOfHealing::new, extra(healing, living, NEED));
		} finally {
			Random.popGenerator();
		}
	}

	/** Lays so many things about in ordinary rooms, while there is room. */
	static void lay(Level level, Supplier<Item> kind, int count) {
		for (int i = 0; i < count; i++) {
			int cell = room(level);
			if (cell < 0) return;
			level.drop(kind.get(), cell);
		}
	}

	/** A free cell in an ordinary room to lay something on, or -1. */
	static int room(Level level) {
		int cell = ((DropCellAccess) level).spdcoop$dropCell();
		// The game tramples the grass under what it lays down, so that it can be seen.
		if (cell >= 0 && (level.map[cell] == Terrain.HIGH_GRASS || level.map[cell] == Terrain.FURROWED_GRASS)) {
			level.map[cell] = Terrain.GRASS;
			level.losBlocking[cell] = false;
		}
		return cell;
	}
}
