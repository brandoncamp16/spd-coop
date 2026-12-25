package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.Dewdrop;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.journal.Guidebook;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.Key;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CeremonialCandle;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.PathFinder;
import java.util.ArrayList;
import spdcoop.api.Thrown;

/**
 * A hero picks up whatever they walk over, without stopping, and what they threw themselves also from the cells
 * beside them, unless they lie in a door. What doesn't fit in the bag stays where it is, and so does what another hero threw.
 */
public final class PickUp {
	private PickUp() {}

	/** Everything loose on the hero's cell. Chests, shop goods and the like still need a click. */
	public static void sweep(Hero hero) {
		sweep(hero, hero.pos, false);
		for (int by : PathFinder.NEIGHBOURS8) {
			int cell = hero.pos + by;
			if (cell >= 0 && cell < Dungeon.level.length() && Dungeon.level.adjacent(hero.pos, cell) && !Dungeon.level.solid[cell] && !doorway(cell)) sweep(hero, cell, true);
		}
	}

	/** What lies in a door holds it open, so it stays there until somebody steps on it. */
	private static boolean doorway(int cell) { return Dungeon.level.map[cell] == Terrain.DOOR || Dungeon.level.map[cell] == Terrain.OPEN_DOOR; }

	private static void sweep(Hero hero, int cell, boolean own) {
		Heap heap = Dungeon.level.heaps.get(cell);
		if (heap == null || heap.type != Heap.Type.HEAP) return;
		for (Item item : new ArrayList<>(heap.items)) {
			if (own && !(item instanceof Thrown t && t.spdcoop$by() == hero.id())) continue;
			if (leave(hero, item) || !item.doPickUp(hero, cell)) continue;
			heap.remove(item);
			if (!quiet(hero, item)) GLog.i(Messages.capitalize(Messages.get(hero, "you_now_have", item.name())));
		}
	}

	/** Things a player walking past would not want to touch. A click still takes them. */
	private static boolean leave(Hero hero, Item item) {
		if (Thrown.Party.keeper(hero.id(), item) != null) return true;
		if (item instanceof Bomb b) return b.fuse != null; // picking it up would put it out
		if (item instanceof CeremonialCandle) { // set down for the ritual
			return CeremonialCandle.ritualPos != 0 && Dungeon.level.distance(hero.pos, CeremonialCandle.ritualPos) <= 1;
		}
		if (item instanceof Dewdrop) { // of no use right now, and the game would say so every time
			Waterskin flask = hero.belongings.getItem(Waterskin.class);
			return (flask == null || flask.isFull()) && hero.HP >= hero.HT && !hero.hasTalent(Talent.SHIELDING_DEW);
		}
		return false;
	}

	/** Items that say so themselves, the same ones as in the original. */
	private static boolean quiet(Hero hero, Item item) {
		return item instanceof Dewdrop || item instanceof Key || item instanceof Guidebook
				|| item instanceof TimekeepersHourglass.sandBag || item instanceof DriedRose.Petal
				|| item instanceof MissileWeapon m && !MissileWeapon.UpgradedSetTracker.pickupValid(hero, m);
	}
}
