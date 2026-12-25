package spdcoop.controller.logic;

import java.util.Locale;
import java.util.Map;
import spdcoop.controller.logic.PadNames.Family;

/**
 * Small pictures of controller buttons, nine pixels high, drawn from scratch: rows of ARGB colours. Face
 * buttons are round, shoulder buttons and triggers are keys, and sticks have an arrow the way they are
 * pushed.
 */
public final class GlyphArt {
	public static final int HEIGHT = 9;
	private static final int NONE = 0, EDGE = 0xFF111111, DARK = 0xFF333A44, LIGHT = 0xFFE8E8E8, KEY = 0xFFD6D6D6, INK = 0xFF1C1C1C, DIM = 0xFF6A7482;
	private static final int GREEN = 0xFF4CA83C, RED = 0xFFD8453B, BLUE = 0xFF3C7FD8, YELLOW = 0xFFE0AE24;

	private static final String[] DISC = {"  ooooo  ", " o#####o ", "o#######o", "o#######o", "o#######o", "o#######o", "o#######o", " o#####o ", "  ooooo  "};
	private static final String[] CROSS = {"x   x", " x x ", "  x  ", " x x ", "x   x"}, CIRCLE = {" xxx ", "x   x", "x   x", "x   x", " xxx "};
	private static final String[] SQUARE = {"xxxxx", "x   x", "x   x", "x   x", "xxxxx"}, TRIANGLE = {"  x  ", "  x  ", " x x ", " x x ", "xxxxx"};
	private static final String[] LINES = {"xxxxx", "     ", "xxxxx", "     ", "xxxxx"}, PANES = {"xxx  ", "x xxx", "x x x", "xxx x", "  xxx"};
	private static final String[] PLUS = {"  x  ", "  x  ", "xxxxx", "  x  ", "  x  "}, MINUS = {"     ", "     ", "xxxxx", "     ", "     "};
	private static final String[] PREVIOUS = {"    x", "  xxx", "xxxxx", "  xxx", "    x"}, NEXT = {"x    ", "xxx  ", "xxxxx", "xxx  ", "x    "};

	/** Letters of three by five, one group of three for each row. */
	private static final Map<Character, String> FONT = Map.ofEntries(
			Map.entry('A', " x x xxxxx xx x"), Map.entry('B', "xx x xxx x xxx "), Map.entry('C', " xxx  x  x   xx"), Map.entry('D', "xx x xx xx xxx "),
			Map.entry('E', "xxxx  xx x  xxx"), Map.entry('F', "xxxx  xx x  x  "), Map.entry('G', " xxx  x xx x xx"), Map.entry('H', "x xx xxxxx xx x"),
			Map.entry('I', "xxx x  x  x xxx"), Map.entry('J', "  x  x  xx x x "), Map.entry('K', "x xx xxx x xx x"), Map.entry('L', "x  x  x  x  xxx"),
			Map.entry('M', "x xxxxxxxx xx x"), Map.entry('N', "xx x xx xx xx x"), Map.entry('O', " x x xx xx x x "), Map.entry('P', "xx x xxx x  x  "),
			Map.entry('Q', " x x xx x x  xx"), Map.entry('R', "xx x xxx x xx x"), Map.entry('S', " xxx   x   xxx "), Map.entry('T', "xxx x  x  x  x "),
			Map.entry('U', "x xx xx xx xxxx"), Map.entry('V', "x xx xx xx x x "), Map.entry('W', "x xx xxxxxxxx x"), Map.entry('X', "x xx x x x xx x"),
			Map.entry('Y', "x xx x x  x  x "), Map.entry('Z', "xxx  x x x  xxx"),
			Map.entry('0', "xxxx xx xx xxxx"), Map.entry('1', " x xx  x  x xxx"), Map.entry('2', "xx   x x x  xxx"), Map.entry('3', "xx   x x   xxx "),
			Map.entry('4', "x xx xxxx  x  x"), Map.entry('5', "xxxx  xx   xxx "), Map.entry('6', " xxx  xxxx xxxx"), Map.entry('7', "xxx  x x  x  x "),
			Map.entry('8', "xxxx xxxxx xxxx"), Map.entry('9', "xxxx xxxx  xxx "), Map.entry('+', "    x xxx x    "), Map.entry('-', "      xxx      "), Map.entry('.', "             x "));

	private GlyphArt() {}

	/** The picture for an input, or null when there is none to show. */
	public static int[][] draw(String input, Family family, boolean known) {
		if (input == null || input.isEmpty()) return null;
		if (!known && family != null) {
			String g = PadNames.guess(input, family);
			if (g != null) return draw(g, family, true);
		}
		char kind = input.charAt(0), end = input.charAt(input.length() - 1);
		if (kind == 'h') return pad("udlr".indexOf(end));
		int n = PadNames.number(input);
		if (!known) return key((kind == 'a' ? "AX " : "BTN ") + (n + 1) + (kind == 'a' ? "" + end : ""));
		if (kind == 'a') {
			if (n >= 4) return trigger(PadNames.trigger(n == 4, family));
			return stick(n < 2 ? "L" : "R", n % 2 == 1 ? end == '-' ? 0 : 1 : end == '-' ? 2 : 3);
		}
		if (n < 4) return face(n, family);
		if (n >= 11 && n <= 14) return pad(n - 11);
		return switch (n) {
			case 4 -> switch (family) {
				case XBOX, STEAM -> disc(DARK, PANES, LIGHT);
				case XBOX_360 -> disc(DARK, PREVIOUS, LIGHT);
				case NINTENDO, GAMECUBE -> disc(DARK, MINUS, LIGHT);
				default -> key(PadNames.of(input, family, true));
			};
			case 6 -> switch (family) {
				case XBOX, STEAM -> disc(DARK, LINES, LIGHT);
				case XBOX_360 -> disc(DARK, NEXT, LIGHT);
				case NINTENDO -> disc(DARK, PLUS, LIGHT);
				default -> key(PadNames.of(input, family, true));
			};
			case 7, 8 -> press(n == 7 ? "L" : "R", family.numbered());
			case 9, 10 -> key(PadNames.of(input, family, true));
			default -> key(PadNames.of(input, family, true).replace("paddle ", "P"));
		};
	}

	private static int[][] face(int n, Family f) {
		if (f.playStation()) return switch (n) {
			case 0 -> disc(DARK, CROSS, 0xFF8CB8F0);
			case 1 -> disc(DARK, CIRCLE, 0xFFFF7A70);
			case 2 -> disc(DARK, SQUARE, 0xFFF59AD8);
			default -> disc(DARK, TRIANGLE, 0xFF5CD6A8);
		};
		String letter = PadNames.of("b" + n, f, true);
		if (f == Family.GAMECUBE) return disc(letter.equals("A") ? GREEN : letter.equals("B") ? RED : DIM, letter(letter.charAt(0)), 0xFFFFFFFF);
		if (f == Family.NINTENDO || f == Family.STEAM) return disc(DARK, letter(letter.charAt(0)), 0xFFFFFFFF);
		return disc(new int[] {GREEN, RED, BLUE, YELLOW}[n], letter(letter.charAt(0)), 0xFFFFFFFF);
	}

	// ---- shapes

	private static String[] letter(char c) {
		String bits = FONT.getOrDefault(c, "               ");
		String[] rows = new String[5];
		for (int i = 0; i < 5; i++) rows[i] = bits.substring(i * 3, i * 3 + 3);
		return rows;
	}

	private static int[][] disc(int fill, String[] picture, int ink) {
		int[][] g = new int[HEIGHT][9];
		stamp(g, DISC, 0, 0, fill);
		stamp(g, picture, (9 - picture[0].length()) / 2, 2, ink);
		return g;
	}

	private static int[][] key(String text) { return key(text, KEY, INK, false); }
	/** A trigger is rounder on top than a shoulder button. */
	private static int[][] trigger(String text) { return key(text, DIM, 0xFFFFFFFF, true); }

	private static int[][] key(String text, int fill, int ink, boolean round) {
		String t = text.toUpperCase(Locale.ROOT);
		int w = Math.max(9, t.length() * 4 + 3);
		int[][] g = new int[HEIGHT][w];
		for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < w; x++) {
			int in = Math.min(x, w - 1 - x), corner = round && y < 3 ? 3 - y : y == 0 || y == HEIGHT - 1 ? 1 : 0;
			if (in < corner) continue;
			boolean edge = in == 0 || y == 0 || y == HEIGHT - 1 || in == corner;
			g[y][x] = edge ? EDGE : fill;
		}
		int x = (w - (t.length() * 4 - 1)) / 2;
		for (char c : t.toCharArray()) {
			stamp(g, letter(c), x, 2, ink);
			x += 4;
		}
		return g;
	}

	/** Directions: up, down, left, right. */
	private static int[][] pad(int way) {
		int[][] g = new int[HEIGHT][9];
		for (int y = 0; y < 9; y++) for (int x = 0; x < 9; x++) {
			boolean up = x >= 2 && x <= 6, across = y >= 2 && y <= 6;
			if (!up && !across) continue;
			boolean edge = up && !across && (x == 2 || x == 6 || y == 0 || y == 8) || across && !up && (y == 2 || y == 6 || x == 0 || x == 8)
					|| (x == 2 || x == 6) && (y == 2 || y == 6);
			boolean on = way == 0 && up && y < 4 || way == 1 && up && y > 4 || way == 2 && across && x < 4 || way == 3 && across && x > 4;
			g[y][x] = edge ? EDGE : on ? 0xFFFFFFFF : DIM;
		}
		return g;
	}

	private static int[][] stick(String side, int way) {
		int[][] g = new int[HEIGHT][14];
		copy(disc(DARK, letter(side.charAt(0)), LIGHT), g, 0);
		String[] arrow = switch (way) {
			case 0 -> new String[] {"  x  ", " xxx ", "xxxxx"};
			case 1 -> new String[] {"xxxxx", " xxx ", "  x  "};
			case 2 -> new String[] {"  x", " xx", "xxx", " xx", "  x"};
			default -> new String[] {"x  ", "xx ", "xxx", "xx ", "x  "};
		};
		stamp(g, arrow, way < 2 ? 9 : 10, way < 2 ? 3 : 2, 0xFFFFFFFF);
		return g;
	}

	/** A stick pushed in. */
	private static int[][] press(String side, boolean number) {
		if (number) return disc3(side);
		int[][] g = new int[HEIGHT][14];
		copy(disc(DARK, letter(side.charAt(0)), LIGHT), g, 0);
		stamp(g, new String[] {"  x  ", "  x  ", "xxxxx", " xxx ", "  x  ", "     ", "xxxxx"}, 9, 1, 0xFFFFFFFF);
		return g;
	}

	private static int[][] disc3(String side) { return key(side + "3", DARK, LIGHT, true); }

	private static void copy(int[][] from, int[][] to, int at) {
		for (int y = 0; y < from.length; y++) System.arraycopy(from[y], 0, to[y], at, from[y].length);
	}

	/** Draws 'o' as an edge and anything else but a space in this colour. */
	private static void stamp(int[][] g, String[] rows, int x, int y, int color) {
		for (int r = 0; r < rows.length; r++) for (int c = 0; c < rows[r].length(); c++) {
			char p = rows[r].charAt(c);
			if (p != ' ') g[y + r][x + c] = p == 'o' ? EDGE : color;
		}
	}
}
