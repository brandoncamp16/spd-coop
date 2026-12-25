package spdcoop.controller;

import com.watabou.utils.GameSettings;

/** Controller choices, stored with the game's own settings. */
public final class PadSettings {
	private static final String DEAD_ZONE = "spdcoop_pad_dead_zone";
	private static final String VIBRATION = "spdcoop_pad_vibration";
	private static final String GLYPHS = "spdcoop_pad_glyphs";
	private static final String WHEEL = "spdcoop_wheel";
	private static final String STAY = "spdcoop_pad_stay_in_section";
	private static final String DPAD_ONLY = "spdcoop_pad_dpad_inventory";

	private static final String NEXT = "spdcoop_pad_next_alike";

	private static final String MODERN = "spdcoop_pad_modern";
	private static final String STICKY = "spdcoop_pad_sticky_cursor";
	private static final String STEPS = "spdcoop_pad_step_speed";

	private PadSettings() {}

	/** The modern controls and not the classic ones, which are what everybody starts with. */
	public static boolean modern() { return GameSettings.getBoolean(MODERN, false); }
	public static void modern(boolean on) { GameSettings.put(MODERN, on); }

	/** Stick dead zone in hundredths (default 35 = 0.35). */
	public static float deadZone() { return GameSettings.getInt(DEAD_ZONE, 35, 0, 90) / 100f; }
	public static void deadZone(int hundredths) { GameSettings.put(DEAD_ZONE, hundredths); }

	public static boolean vibration() { return GameSettings.getBoolean(VIBRATION, true); }
	public static void vibration(boolean on) { GameSettings.put(VIBRATION, on); }

	/** The row of buttons along the bottom of the dungeon. */
	public static boolean glyphs() { return GameSettings.getBoolean(GLYPHS, true); }
	public static void glyphs(boolean on) { GameSettings.put(GLYPHS, on); }

	/** One button for a wheel of the quick items, and not the row of six. */
	public static boolean wheel() { return GameSettings.getBoolean(WHEEL, false); }
	public static void wheel(boolean on) { GameSettings.put(WHEEL, on); }

	/** In the inventory, moving stays in the section the cursor is in, and only L2 and R2 go to another. */
	public static boolean stay() { return GameSettings.getBoolean(STAY, false); }
	public static void stay(boolean on) { GameSettings.put(STAY, on); }

	/** Only the D-pad moves through the inventory, and the left stick walks while it is open. */
	public static boolean dpadOnly() { return GameSettings.getBoolean(DPAD_ONLY, false); }
	public static void dpadOnly(boolean on) { GameSettings.put(DPAD_ONLY, on); }

	/** The cursor goes slower over an enemy while something is aimed. Modern controls only. */
	public static boolean sticky() { return GameSettings.getBoolean(STICKY, true); }
	public static void sticky(boolean on) { GameSettings.put(STICKY, on); }

	/** How fast a held stick or D-pad goes from one thing to the next, from 1 to 5. Modern controls only. */
	public static int stepSpeed() { return GameSettings.getInt(STEPS, 3, 1, 5); }
	public static void stepSpeed(int level) { GameSettings.put(STEPS, level); }

	/** When the item of the marked quickslot is used up, the next one of its kind is marked. */
	public static boolean nextAlike() { return GameSettings.getBoolean(NEXT, true); }
	public static void nextAlike(boolean on) { GameSettings.put(NEXT, on); }
}
