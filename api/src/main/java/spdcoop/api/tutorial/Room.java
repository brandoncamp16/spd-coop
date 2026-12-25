package spdcoop.api.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;

/** The practice room, as lessons see it. It is empty when a lesson begins. */
public interface Room {
	/** Puts a training rat this many steps from the hero. A tame one stands still and does nothing. */
	Char rat(int steps, int health, boolean tame);

	/** Gives the hero an item, already identified. */
	void give(Item item);

	/** Leaves an item this many steps from the hero. Returns the cell. */
	int leave(Item item, int steps);
}
