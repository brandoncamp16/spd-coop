package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import spdcoop.api.ClassItem;

/** The ability button of a hero without an ability: it uses the item of their class. */
public final class ClassButton {
	private ClassButton() {}

	/** Uses it now, or as soon as the hero is free. False if there is no such item. */
	public static boolean press() {
		Hero h = Dungeon.hero;
		Item item = ClassItem.of(h);
		if (item == null || !h.isAlive()) return false;
		if (item.usesTargeting) Ranged.take(item);
		else if (h.ready || RealTime.replica != null) item.execute(h); // the host waits by itself
		else if (RealTime.active()) {
			QuickKeys.key(QuickKeys.CLASS_ITEM, true);
			QuickKeys.key(QuickKeys.CLASS_ITEM, false);
		}
		return true;
	}
}
