package spdcoop.base.ui;

import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.watabou.utils.GameSettings;

/** How many quickslots the player wants on the screen, and in how many rows. Without extra ones the toolbar is the game's own. */
public final class SlotBar {
	/** What the game itself has. */
	public static final int USUAL = 6;
	private static final String EXTRA = "spdcoop_extra_quickslots", LONG = "spdcoop_quickslots_long";

	private SlotBar() {}

	/** Slots beyond the game's six. Only the quickslots mod makes room for any. */
	public static int extra() { return Math.min(Math.max(0, GameSettings.getInt(EXTRA, -1, -1, USUAL)), Math.max(0, QuickSlot.SIZE - USUAL)); }

	/**
	 * The first time there is a screen to go by: as many as fit beside the game's own in one row. That is kept, as a
	 * slot must not go away with its item when the window gets smaller.
	 */
	public static void begin(float room) { if (GameSettings.getInt(EXTRA, -1, -1, USUAL) < 0) extra(extraThatFit(room)); }

	static int extraThatFit(float room) { return Math.max(0, Math.min(USUAL, fit(room) - USUAL)); }

	private static int fit(float room) { return (int) ((room - 3) / 18); } // 18 each, with 3 for the two ends
	public static void extra(int slots) { GameSettings.put(EXTRA, slots); }

	/** All in one row as far as the screen allows, as to begin with, and not stacked. */
	public static boolean inOneRow() { return GameSettings.getBoolean(LONG, true); }
	public static void inOneRow(boolean on) { GameSettings.put(LONG, on); }

	/** All the slots there are for the player. */
	public static int count() { return USUAL + extra(); }

	/**
	 * How many slots go in one row.
	 *
	 * @param usual what the game shows on a screen this wide
	 * @param room the width that is free for them
	 */
	public static int columns(int count, int usual, float room, boolean oneRow) {
		int fit = Math.max(usual, fit(room));
		return Math.min(count, oneRow ? fit : Math.min(USUAL, fit));
	}

	public static int rows(int count, int columns) { return (count + columns - 1) / columns; }
}
