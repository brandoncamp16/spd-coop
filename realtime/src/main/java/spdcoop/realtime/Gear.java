package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KindOfWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;

/**
 * Weapons, armor and rings in quickslots. A press puts on what is not worn. What it takes the place of goes to the slot that was pressed,
 * and if that had a slot of its own, what is worn now is found there. So each slot stays what the player is used to.
 */
public final class Gear {
	/** What a worn thing without any use of its own does, so that it can be in a slot all the same. The game has this for the Cape of Thorns. */
	private static final String NOTHING = "NONE";

	private record Off(Item item, int slot) {}
	/** What the hero has just taken off, and the slot it was in or -1. A host has several floors. */
	private static final ThreadLocal<Off> OFF = new ThreadLocal<>();

	private Gear() {}

	private static boolean is(Item i) { return i instanceof Armor || i instanceof Ring || i instanceof KindOfWeapon && !(i instanceof MissileWeapon || i instanceof SpiritBow); }

	/** What using this item does, if the game says {@code rules}. */
	public static String action(Item i, String rules) { return !is(i) ? rules : !i.isEquipped(Dungeon.hero) ? EquipableItem.AC_EQUIP : rules == null ? NOTHING : rules; }

	/** The slot of this item was pressed. Returns whether that was all. */
	public static boolean pressed(Item i) {
		Hero h = Dungeon.hero;
		if (h == null || !h.isAlive() || !h.ready || !is(i) || !h.belongings.contains(i)) return false;
		if (!i.isEquipped(h)) i.execute(h); // here, as the game might aim with it next
		else if (NOTHING.equals(i.defaultAction())) GLog.i(Messages.titleCase(i.name()) + " is equipped already.");
		else return false;
		return true;
	}

	public static void begins() { OFF.remove(); }

	public static void off(Item i, int slot) { OFF.set(new Off(i, slot)); }

	/** Something that was in this slot has been put on. */
	public static void on(QuickSlot all, int slot, Item worn) {
		Off off = OFF.get();
		OFF.remove();
		if (off == null || off.item == worn || !is(off.item) || !worn.isEquipped(Dungeon.hero) || !Dungeon.hero.belongings.backpack.contains(off.item)) {
			all.setSlot(slot, worn);
			return;
		}
		all.setSlot(slot, off.item);
		if (off.slot >= 0 && off.slot != slot) all.setSlot(off.slot, worn);
	}
}
