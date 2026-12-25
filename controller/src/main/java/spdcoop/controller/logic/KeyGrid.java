package spdcoop.controller.logic;

import java.util.ArrayList;
import java.util.List;

/** The keys of the keyboard that a controller types on, and the one that is marked. */
public final class KeyGrid {
	/** Keys that write nothing. A space does. */
	public static final String SHIFT = "Shift", MORE = "More", DELETE = "Delete", DONE = "Done", SPACE = "Space";
	/** All rows are this many keys wide. */
	public static final int WIDE = 10;
	private static final String[] LETTERS = {"1234567890", "qwertyuiop", "asdfghjkl-", "zxcvbnm.:_"};
	private static final String[] SIGNS = {"1234567890", "!?,;'\"()[]", "@#$%&*+=/\\", "<>{}|~^.:_"};

	/** One key: which columns it takes. */
	public record Key(String name, int row, int from, int to) {
		public boolean writes() { return name.length() == 1 || name.equals(SPACE); }
		public String text() { return name.equals(SPACE) ? " " : name; }
	}

	private boolean upper, signs;
	private int row = 1, column;

	public boolean upper() { return upper; }
	public boolean signs() { return signs; }
	public void shift() { upper = !upper; }
	public void more() { signs = !signs; }

	public List<Key> keys() {
		List<Key> out = new ArrayList<>();
		String[] rows = signs ? SIGNS : LETTERS;
		for (int y = 0; y < rows.length; y++) {
			for (int x = 0; x < WIDE; x++) {
				String k = rows[y].substring(x, x + 1);
				out.add(new Key(upper && !signs ? k.toUpperCase(java.util.Locale.ROOT) : k, y, x, x));
			}
		}
		int y = rows.length;
		out.add(new Key(SHIFT, y, 0, 1));
		out.add(new Key(MORE, y, 2, 3));
		out.add(new Key(SPACE, y, 4, 5));
		out.add(new Key(DELETE, y, 6, 7));
		out.add(new Key(DONE, y, 8, 9));
		return out;
	}

	public Key marked() {
		for (Key k : keys()) if (k.row() == row && k.from() <= column && column <= k.to()) return k;
		throw new IllegalStateException();
	}

	/** Goes to the key beside, above or below, and from the last one on to the first. */
	public void move(int dx, int dy) {
		if (dx != 0) {
			Key at = marked();
			column = Math.floorMod(dx > 0 ? at.to() + 1 : at.from() - 1, WIDE);
		}
		if (dy != 0) row = Math.floorMod(row + dy, LETTERS.length + 1);
	}
}
