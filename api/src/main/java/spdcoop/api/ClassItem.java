package spdcoop.api;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;

/** The item that only the hero's own class begins with and can use whenever they like. */
public final class ClassItem {
	private ClassItem() {}

	/** Null for warriors and duelists, who have none, and for whoever has lost it. */
	public static Item of(Hero h) {
		if (h == null || h.heroClass == null) return null;
		Class<? extends Item> type = switch (h.heroClass) {
			case ROGUE -> CloakOfShadows.class;
			case CLERIC -> HolyTome.class;
			case MAGE -> MagesStaff.class;
			case HUNTRESS -> SpiritBow.class;
			default -> null;
		};
		if (type == null) return null;
		for (Item i : h.belongings) if (type.isInstance(i) && (!h.belongings.lostInventory() || i.keptThroughLostInventory())) return i;
		return null;
	}
}
