package spdcoop.controller.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.controller.logic.PadNames.Family;
import spdcoop.controller.logic.PadWords.Line;

/**
 * The picture of a controller with a line from every button to what it does. Where the screen has no room for
 * that, the words are in two columns below it, or alone. All in the units of the game's interface.
 */
public final class PadSheet {
	/** The whole picture with lines, and the first row that labels may use. The rows above are for the title and the pages. */
	public static final int WIDE = 384, TALL = 206, FROM = 33;
	/** Without lines: at least this wide with the controller above, and where the words begin then. */
	public static final int NARROW = PadArt.WIDTH, BELOW = 164;
	private static final int ROW = 9, PAD_X = 114, PAD_Y = 39, NARROW_Y = 24;
	/** Where lines meet the pictures of the buttons, and the last row for words. */
	private static final int LEFT_EDGE = 98, RIGHT_EDGE = 286, LAST = TALL - 8;

	private static final int WHITE = 0xFFFFFF, GREEN = 0x9FE08F, ORANGE = 0xF2C05C, LIT = 0xFFE070;
	private static final int LINE = 0xFFD6D9CC, FADED = 0xFF6A6D64, SHADE = 0xFF1B1C19, GROUND = 0xFF3E4039;

	private static final List<String> LEFT = List.of("a4+", "b9", "b4", PadArt.LEFT, PadArt.PAD, "b17", "b19"),
			RIGHT = List.of("a5+", "b10", "b6", "b3", "b2", "b1", "b0", PadArt.RIGHT, "b16", "b18");

	/** One line of words. {@code x} is where it begins, or where it ends if it is {@code before} its button; {@code y} is its top. */
	public record Text(Line line, String key, int x, int y, boolean before, int color) {}

	public final int width, height;
	/** Colours as ARGB, row by row; 0 is see-through. */
	public final int[][] pixels;
	public final List<Text> texts = new ArrayList<>();

	private final Family family;
	private final Map<String, List<Line>> labels;
	private final Set<String> lit;

	private PadSheet(int width, int height, Family family, Map<String, List<Line>> labels, Set<String> lit) {
		this.width = width;
		this.height = height;
		pixels = new int[height][width];
		this.family = family;
		this.labels = labels;
		this.lit = lit;
	}

	/** What every button of this kind of controller does. */
	public static Map<String, List<Line>> labels(Family family, PadWords.Page page, PadMap map, boolean known, PadWords.Rules rules) {
		Map<String, List<Line>> out = new HashMap<>();
		for (String key : new PadArt(family).spots().keySet()) {
			// On an unknown one from Nintendo A and B are the other way round; see PadNames.
			String at = known || family != Family.NINTENDO ? key : key.equals("b0") ? "b1" : key.equals("b1") ? "b0" : key;
			out.put(key, PadWords.label(page, at, map, known, rules));
		}
		return out;
	}

	/** With lines. */
	public static PadSheet wide(Family family, Map<String, List<Line>> labels, Set<String> lit, float[] tilt) {
		PadSheet s = new PadSheet(WIDE, TALL, family, labels, lit);
		s.connect(s.art(new PadArt(family, lit, tilt), PAD_X, PAD_Y));
		return s;
	}

	/** Without lines. {@code picture}: there is room for the controller itself. */
	public static PadSheet narrow(Family family, Map<String, List<Line>> labels, Set<String> lit, float[] tilt, int width, boolean picture) {
		int columns = width >= NARROW ? 2 : 1, top = picture ? BELOW : NARROW_Y + 4;
		List<List<String>> sides = List.of(there(LEFT, labels), there(RIGHT, labels));
		int[] ends = {top, top};
		for (int side = 0; side < 2; side++) for (String k : sides.get(side)) ends[columns == 1 ? 0 : side] += rows(labels.get(k)) * ROW + 1;
		PadSheet s = new PadSheet(width, Math.max(ends[0], ends[1]) + 1, family, labels, lit);
		if (picture) s.art(new PadArt(family, lit, tilt), (width - PadArt.WIDTH) / 2, NARROW_Y);
		int y = top;
		for (int side = 0; side < 2; side++) {
			if (columns == 2) y = top;
			for (String k : sides.get(side)) {
				s.label(k, columns == 1 ? 0 : side * width / 2, y, false);
				y += rows(labels.get(k)) * ROW + 1;
			}
		}
		return s;
	}

	private static List<String> there(List<String> keys, Map<String, List<Line>> labels) { return new ArrayList<>(keys.stream().filter(labels::containsKey).toList()); }

	private static int rows(List<Line> label) { return Math.max(1, label.size()); }

	private Map<String, PadArt.Spot> art(PadArt art, int left, int top) {
		copy(art.pixels(), left, top);
		// A button that does nothing here is faded, on the controller as well.
		for (var e : art.spots().entrySet()) {
			PadArt.Spot q = e.getValue();
			if (!e.getKey().matches("b\\d+") || q.half() != 5 || !labels.get(e.getKey()).isEmpty() || lit.contains(e.getKey())) continue;
			int x = left + (int) Math.round(q.x() - 4.5), y = top + (int) Math.round(q.y() - 4.5);
			for (int j = y; j < y + 9; j++) for (int i = x; i < x + 9; i++) if (pixels[j][i] != 0) pixels[j][i] = PadShapes.mix(pixels[j][i], 0xFF434850, 0.55);
		}
		return art.spots();
	}

	/** Where a line leaves its button, and the row it goes to the side in. */
	private record End(int x, int y, int row) {}

	private void connect(Map<String, PadArt.Spot> spots) {
		List<int[]> lines = new ArrayList<>();
		for (int side = 0; side < 2; side++) {
			boolean left = side == 0;
			Map<String, End> ends = new HashMap<>();
			List<String> keys = there(left ? LEFT : RIGHT, labels);
			for (String k : keys) ends.put(k, end(k, spots.get(k), left));
			keys.sort(Comparator.comparing(k -> ends.get(k).row()));
			Map<String, Integer> at = place(keys, ends, left);

			// Each line that changes its row does so in a lane of its own, so that no two cross.
			int down = 0, up = 0;
			for (String k : keys) if (at.get(k) < ends.get(k).row()) up++;
			for (String k : keys) {
				End e = ends.get(k);
				int y = at.get(k), lane = y > e.row() ? 2 * down++ : y < e.row() ? 2 * --up : 0;
				int color = held(k) ? 0xFF000000 | LIT : labels.get(k).isEmpty() ? FADED : LINE;
				lines.add(new int[] {left ? LEFT_EDGE : RIGHT_EDGE, y, left ? 101 + lane : 283 - lane, e.row(), e.x(), e.y(), color});
				int wide = mark(k, 0, 0, false);
				label(k, left ? 96 - wide : 289, y - 4, left);
			}
		}
		int[][] under = new int[height][];
		for (int y = 0; y < height; y++) under[y] = pixels[y].clone();
		for (int pass = 0; pass < 2; pass++) for (int[] q : lines) {
			int[][] parts = {{q[0], q[1], q[2], q[1]}, {q[2], q[1], q[2], q[3]}, {q[2], q[3], q[4], q[3]}, {q[4], q[3], q[4], q[5]}};
			for (int[] p : parts) line(p, pass == 0 ? 1 : 0, pass == 0 ? SHADE : q[6], under);
		}
		for (int[] q : lines) for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) pixels[q[5] + j][q[4] + i] = q[6];
	}

	/** Lines are dark where they cross something white. */
	private void line(int[] p, int around, int color, int[][] under) {
		for (int y = Math.min(p[1], p[3]) - around; y <= Math.max(p[1], p[3]) + around; y++) for (int x = Math.min(p[0], p[2]) - around; x <= Math.max(p[0], p[2]) + around; x++) {
			boolean white = under[y][x] != 0 && PadShapes.light(under[y][x]);
			if (!white) pixels[y][x] = color;
			else if (around == 0) pixels[y][x] = color == LINE ? 0xFF3A3D44 : color;
		}
	}

	/** Buttons in the middle are left upwards, so that their lines do not cross other buttons. */
	private End end(String k, PadArt.Spot s, boolean left) {
		int x = (int) Math.round(s.x()), y = (int) Math.round(s.y()), half = (int) Math.round(s.half());
		int ex = x + (left ? -half : half), ey = y, row = y;
		if (k.equals("b4") || k.equals("b6")) {
			row = switch (family) {
				case XBOX -> 29;
				case XBOX_360 -> 41;
				case PS3, PS4 -> 27;
				case PS5, STEAM -> 26;
				case NINTENDO -> 28;
				case GAMECUBE -> 33;
			};
			ex = x;
			ey = y - (half < 3 ? 4 : half < 5 ? 3 : 5);
		} else if (family == Family.GAMECUBE && (k.equals("b2") || k.equals("b0"))) {
			ex = x + 4;
			ey = row = y + (k.equals("b2") ? 3 : 7);
		} else if (k.equals("b2")) {
			ex = x;
			ey = row = y - 5;
		} else if (family == Family.STEAM && (k.equals(PadArt.LEFT) || k.equals(PadArt.RIGHT))) {
			row = 62;
			ex = x;
			ey = y + 10;
		}
		return new End(ex + PAD_X, ey + PAD_Y, row + PAD_Y);
	}

	/** The row for the first line of every label: near its button, from the top down, and closer together if there are many. */
	private Map<String, Integer> place(List<String> keys, Map<String, End> ends, boolean left) {
		Map<String, Integer> out = new HashMap<>();
		int lift = left ? 8 : 11;
		for (int gap = family == Family.STEAM ? 3 : left ? 6 : 5; gap >= 0; gap--) {
			int end = FROM;
			for (String k : keys) {
				int row = ends.get(k).row(), y = Math.max(row - lift, end);
				if (y <= row && row - y < 4) y = row;
				out.put(k, y);
				end = y + rows(labels.get(k)) * ROW + gap;
			}
			if (end - gap <= LAST) break;
		}
		return out;
	}

	private boolean held(String key) { return lit.contains(key) || key.equals(PadArt.LEFT) && lit.contains("b7") || key.equals(PadArt.RIGHT) && lit.contains("b8"); }

	/** The button's picture and its words, beside it on one side or the other. */
	private void label(String key, int x, int y, boolean before) {
		List<Line> lines = labels.get(key);
		int wide = mark(key, x, y, true);
		if (lines.isEmpty()) for (int j = Math.max(0, y); j < Math.min(height, y + 9); j++) for (int i = x; i < x + wide; i++) if (pixels[j][i] != 0) pixels[j][i] = PadShapes.mix(pixels[j][i], GROUND, 0.6);
		for (int i = 0; i < lines.size(); i++) {
			Line l = lines.get(i);
			int color = held(key) ? LIT : l.changed() ? GREEN : l.extra() ? ORANGE : WHITE;
			texts.add(new Text(l, key, before ? x - 3 : x + wide + 3, y + i * ROW, before, color));
		}
	}

	/** A small picture of the button. Sticks and the D-pad have none of a direction. Returns how wide it is. */
	private int mark(String key, int x, int y, boolean draw) {
		boolean stick = key.equals(PadArt.LEFT) || key.equals(PadArt.RIGHT), pad = key.equals(PadArt.PAD);
		int[][] a = GlyphArt.draw(key.equals(PadArt.LEFT) ? "a0-" : stick ? "a2-" : pad ? "b11" : key, family, true);
		int wide = stick || pad ? 9 : a[0].length;
		if (!draw) return wide;
		for (int j = 0; j < a.length; j++) for (int i = 0; i < wide; i++) if (a[j][i] >>> 24 != 0) pixels[y + j][x + i] = pad && a[j][i] == 0xFFFFFFFF ? 0xFF6A7482 : a[j][i];
		return wide;
	}

	/** Draws a button somewhere else in the picture, such as beside the pages. */
	public void button(String key, int x, int y) { mark(key, x, y, true); }

	private void copy(int[][] from, int left, int top) {
		for (int y = 0; y < from.length; y++) for (int x = 0; x < from[y].length; x++) if (from[y][x] != 0 && y + top < height) pixels[y + top][x + left] = from[y][x];
	}
}
