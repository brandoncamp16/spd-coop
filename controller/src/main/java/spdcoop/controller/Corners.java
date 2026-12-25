package spdcoop.controller;

import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Group;

/** Marks what the controller or the mouse is on by its four corners. They lie just outside, so nothing is covered, but never off the screen. */
final class Corners extends Group {
	static final int WHITE = 0xFFFFFFFF, GREEN = 0xFF44FF66;
	private static final float ARM = 4;

	/** Two for each corner. */
	private final ColorBlock[] arms = new ColorBlock[8];

	Corners() { for (int i = 0; i < arms.length; i++) add(arms[i] = new ColorBlock(1, 1, WHITE)); }

	void color(int color) { for (ColorBlock b : arms) b.color(color); }

	/** Around the box with these edges. */
	void around(float left, float top, float right, float bottom) {
		Camera c = camera();
		if (c != null) {
			left = Math.max(left, c.scroll.x + 1);
			top = Math.max(top, c.scroll.y + 1);
			right = Math.min(right, c.scroll.x + c.width - 1);
			bottom = Math.min(bottom, c.scroll.y + c.height - 1);
		}
		float l = left - 1, t = top - 1, arm = Math.min(ARM, Math.max(2, (Math.min(right - left, bottom - top) + 2) / 3));
		for (int i = 0; i < 4; i++) {
			boolean east = i % 2 == 1, low = i > 1;
			put(arms[2 * i], east ? right + 1 - arm : l, low ? bottom : t, arm, 1);
			put(arms[2 * i + 1], east ? right : l, low ? bottom + 1 - arm : t, 1, arm);
		}
	}

	static void put(ColorBlock b, float x, float y, float w, float h) {
		b.x = x;
		b.y = y;
		b.size(w, h);
	}
}
