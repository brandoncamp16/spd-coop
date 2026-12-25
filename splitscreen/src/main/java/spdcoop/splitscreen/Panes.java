package spdcoop.splitscreen;

import java.util.ArrayList;
import java.util.List;

/** How a screen is shared out among the players on this computer. */
public final class Panes {
	public record Pane(int x, int y, int width, int height) {
		static Pane read(String s) {
			String[] n = s.trim().split(" ");
			return new Pane(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]), Integer.parseInt(n[3]));
		}
		String write() { return x + " " + y + " " + width + " " + height; }
	}

	/** Two players one above the other need this much, or their windows and bars do not fit. */
	private static final int ROOMY = 820;

	private Panes() {}

	/** A window at least as high as two players need, as far as the screen allows. */
	static Pane roomy(Pane at, Pane screen) {
		if (at.height() >= ROOMY || screen == null) return at;
		int high = Math.max(at.height(), Math.min(ROOMY, screen.height() * 85 / 100));
		int wide = Math.max(at.width(), Math.min(high * 3 / 2, screen.width() * 9 / 10));
		int x = at.x() + (at.width() - wide) / 2, y = at.y() + (at.height() - high) / 2;
		// With room for the title bar above, and the taskbar below.
		x = Math.max(screen.x(), Math.min(x, screen.x() + screen.width() - wide));
		y = Math.max(screen.y() + screen.height() / 20, Math.min(y, screen.y() + screen.height() * 95 / 100 - high));
		return new Pane(x, y, wide, high);
	}

	/** Two are one above the other if {@code stacked}, or else side by side. Three and four have a quarter each, and that of the fourth stays black without one. */
	public static List<Pane> share(Pane screen, int players, boolean stacked) {
		List<Pane> out = new ArrayList<>();
		if (players <= 1) return List.of(screen);
		int rows = players > 2 || stacked ? 2 : 1, across = players > 2 || !stacked ? 2 : 1;
		for (int r = 0; r < rows; r++) {
			int y = screen.y() + screen.height() * r / rows, bottom = screen.y() + screen.height() * (r + 1) / rows;
			for (int c = 0; c < across && out.size() < players; c++) {
				int x = screen.x() + screen.width() * c / across, right = screen.x() + screen.width() * (c + 1) / across;
				out.add(new Pane(x, y, right - x, bottom - y));
			}
		}
		return out;
	}
}
