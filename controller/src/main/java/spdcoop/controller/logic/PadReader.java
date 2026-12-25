package spdcoop.controller.logic;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Turns what a controller reports into actions: how far each is pushed, and when it goes down and up. */
public final class PadReader {
	/** Down from here on, and up again only below the second, so that a worn trigger doesn't flicker. */
	public static final float DOWN = 0.5f, UP = 0.35f;
	/** Seconds until a held direction repeats in a menu, and between repeats, at the usual speed. */
	private static final float FIRST = 0.35f, NEXT = 0.11f;

	private static final PadAction[] ALL = PadAction.values();

	private final float[] values = new float[ALL.length];
	private final Set<PadAction> down = EnumSet.noneOf(PadAction.class), pressed = EnumSet.noneOf(PadAction.class), released = EnumSet.noneOf(PadAction.class);
	private final Map<PadAction, Float> wait = new EnumMap<>(PadAction.class);
	private final Set<PadAction> repeats = EnumSet.noneOf(PadAction.class);
	/** The same for everything that is not a stick or a trigger, and null in that one itself. */
	private final PadReader buttons;
	/** How much longer or shorter than usual those times are. */
	private float slower = 1;

	public PadReader() { this(true); }

	private PadReader(boolean whole) { buttons = whole ? new PadReader(false) : null; }

	/** How fast a held direction repeats, from 1 to 5. 3 is the usual speed. */
	public void speed(int level) {
		slower = new float[] {1.8f, 1.35f, 1, 0.75f, 0.55f}[Math.max(1, Math.min(5, level)) - 1];
		if (buttons != null) buttons.speed(level);
	}

	/** {@code inputs}: how far each input is pushed, from 0 to 1. What is missing is at rest. */
	public void update(Map<String, Float> inputs, PadMap map, float seconds) {
		if (buttons != null) {
			Map<String, Float> some = inputs;
			if (!inputs.isEmpty()) {
				some = new HashMap<>(inputs);
				some.keySet().removeIf(i -> i.startsWith("a"));
			}
			buttons.update(some, map, seconds);
		}
		pressed.clear();
		released.clear();
		repeats.clear();
		for (PadAction a : ALL) {
			float v = map.pushed(a, inputs);
			values[a.ordinal()] = v;
			boolean was = down.contains(a), is = v >= (was ? UP : DOWN);
			if (is && !was) {
				down.add(a);
				pressed.add(a);
				repeats.add(a);
				wait.put(a, FIRST * slower);
			} else if (!is && was) {
				down.remove(a);
				released.add(a);
			} else if (is) {
				float left = wait.get(a) - seconds;
				if (left <= 0) {
					repeats.add(a);
					left = NEXT * slower;
				}
				wait.put(a, left);
			}
		}
	}

	public float value(PadAction a) { return values[a.ordinal()]; }
	public boolean pressed(PadAction a) { return pressed.contains(a); }
	public boolean released(PadAction a) { return released.contains(a); }
	public boolean held(PadAction a) { return down.contains(a); }
	/** Went down, or has been held long enough to count again. */
	public boolean repeats(PadAction a) { return repeats.contains(a); }

	/** What only the buttons say, the D-pad among them. */
	public PadReader buttons() { return buttons == null ? this : buttons; }
	/** Like {@link #axis}, without the buttons. */
	public float stick(PadAction less, PadAction more) { return buttons().axis(less, more) != 0 ? 0 : axis(less, more); }

	/** -1 to 1 along one direction. */
	public float axis(PadAction less, PadAction more) { return value(more) - value(less); }
	/** -1, 0 or 1 when a menu should move. */
	public int step(PadAction less, PadAction more) { return (repeats(more) ? 1 : 0) - (repeats(less) ? 1 : 0); }
}
