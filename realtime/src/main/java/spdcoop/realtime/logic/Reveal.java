package spdcoop.realtime.logic;

import java.util.ArrayList;
import java.util.List;

/** How far to move the view so that a creature is neither off the screen nor behind something on it. */
public final class Reveal {
	/** x and y are the upper left corner. */
	public record Box(float x, float y, float w, float h) {
		Box moved(float dx, float dy) { return new Box(x + dx, y + dy, w, h); }
		Box wider(float by) { return new Box(x - by, y - by, w + 2 * by, h + 2 * by); }
		boolean in(Box o) { return x >= o.x && y >= o.y && x + w <= o.x + o.w && y + h <= o.y + o.h; }
		boolean touches(Box o) { return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h; }
	}

	/** How far a creature moves across the screen. */
	public record Shift(float x, float y) {
		public static final Shift NONE = new Shift(0, 0);
		private float length() { return Math.abs(x) + Math.abs(y); }
	}

	private Reveal() {}

	/**
	 * The shortest way to show the foe clear of everything in front, with the hero as well. The hero may end up
	 * behind something if there is no other way, but never off the screen. {@link Shift#NONE} when the foe is
	 * in sight already or cannot be shown together with the hero.
	 *
	 * @param margin room to leave round the foe
	 */
	public static Shift shift(Box foe, Box hero, Box screen, List<Box> front, float margin) {
		if (foe.in(screen) && clear(foe, front)) return Shift.NONE;
		// Only places right at an edge can be the nearest that will do.
		Box f = foe.wider(margin);
		List<Float> xs = new ArrayList<>(List.of(0f, screen.x - f.x, screen.x + screen.w - f.x - f.w));
		List<Float> ys = new ArrayList<>(List.of(0f, screen.y - f.y, screen.y + screen.h - f.y - f.h));
		for (Box b : front) {
			xs.add(b.x - f.x - f.w);
			xs.add(b.x + b.w - f.x);
			ys.add(b.y - f.y - f.h);
			ys.add(b.y + b.h - f.y);
		}
		Shift best = null, hidden = null;
		Box room = screen.wider(0.01f); // rounding
		for (float dx : xs) for (float dy : ys) {
			Shift s = new Shift(dx, dy);
			Box there = f.moved(dx, dy), h = hero.moved(dx, dy);
			if (!there.in(room) || !clear(there.wider(-0.01f), front) || !h.in(room)) continue;
			if (hidden == null || s.length() < hidden.length()) hidden = s;
			if (clear(h, front) && (best == null || s.length() < best.length())) best = s;
		}
		return best != null ? best : hidden != null ? hidden : Shift.NONE;
	}

	private static boolean clear(Box b, List<Box> front) {
		for (Box o : front) if (b.touches(o)) return false;
		return true;
	}
}
