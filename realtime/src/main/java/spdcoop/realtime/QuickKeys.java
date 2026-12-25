package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import java.util.function.IntConsumer;

/**
 * Quickslot keys pressed while the hero is busy. The original switches its whole toolbar off then,
 * which in real time is most of the time, so the key would do nothing. Here it is remembered, and
 * used as soon as the hero is free.
 */
public final class QuickKeys {
	/** Seconds a press is remembered. Longer than any ordinary turn. */
	static final float REMEMBER = 2;
	/** Stands for the healing button, which waits its turn like a quickslot. */
	public static final int HEAL = 100;
	/** The same for the ranged button. */
	public static final int RANGED = 101;
	/** And for the class ability. */
	public static final int ABILITY = 102;
	/** And for the item of the hero's class. */
	public static final int CLASS_ITEM = 103;

	private static int slot = -1;
	private static float left;
	/** The slot had something in it when its key was pressed. */
	private static boolean filled;
	/** The key that is down and already dealt with, so that letting go of it does nothing more. */
	private static int down = -1;

	private QuickKeys() {}

	/**
	 * The key for quickslot {@code n}, counted from 0, went down or up. Returns false when the toolbar
	 * should deal with it, which it does as long as the hero is free.
	 */
	public static boolean key(int n, boolean pressed) {
		if (!pressed && down == n) {
			down = -1;
			return true;
		}
		Hero h = Dungeon.hero;
		if (h == null || !h.isAlive()) return false;
		if (h.ready) {
			// A step that waits for the next beat gives way to the item.
			if (pressed && h.curAction != null) NextInput.drop(h);
			return false;
		}
		// Also when the key went down in time but comes up too late: the toolbar would miss that click.
		if (pressed) down = n;
		slot = n;
		left = REMEMBER;
		filled = has(n);
		// Stop walking after this step: the player wants to do something else now.
		NextInput.drop(h);
		return true;
	}

	public static boolean waiting() { return slot >= 0; }
	/** Forgets the press. */
	public static void clear() { slot = -1; }

	/** Called every frame. */
	public static void frame(float elapsed, IntConsumer use) {
		if (slot < 0) return;
		Hero h = Dungeon.hero;
		if (h == null || !h.isAlive() || (left -= elapsed) <= 0) {
			clear();
			return;
		}
		if (!h.ready) return;
		int n = slot;
		clear();
		// The last one was used up meanwhile: nobody asked for another item to be picked for the slot.
		if (filled && !has(n)) return;
		use.accept(n);
	}

	private static boolean has(int n) { return n < QuickSlot.SIZE && Dungeon.quickslot.isNonePlaceholder(n); }
}
