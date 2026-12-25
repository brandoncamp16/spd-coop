package spdcoop.controller.logic;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import spdcoop.controller.logic.PadNames.Family;

/**
 * One controller seen from the front, traced from photographs, and where each of its buttons is. Buttons go by
 * their input, such as {@code b0}; {@link #LEFT}, {@link #RIGHT} and {@link #PAD} are the sticks and the D-pad as a whole.
 */
public final class PadArt extends PadShapes {
	public static final String LEFT = "ls", RIGHT = "rs", PAD = "dp";
	public static final int WIDTH = W, HEIGHT = H;
	/** Where the body begins. The triggers stick out above it. */
	private static final int TOP = 22;
	private static final int WELL = 0xFF17191D, CAP = 0xFF3A3F47, CAP_LIGHT = 0xFF59616C, WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;

	/** The middle of a button, and how far it is from there to its side. */
	public record Spot(double x, double y, double half) {}

	private final Map<String, Spot> spots = new LinkedHashMap<>();
	private final Family family;
	private final Set<String> lit;
	/** Where each stick is pushed, from -1 to 1. */
	private final float[] tilt;

	/** How the numbers of a tracing become places here: its middle, its top and its size. */
	private double middle, start, scale;
	private boolean[][] body;
	private int color, bright, dark;

	public PadArt(Family family) { this(family, Set.of(), new float[4]); }

	/**
	 * @param lit what is held down
	 * @param tilt how far the left stick is pushed to the right and down, and the same for the right one
	 */
	public PadArt(Family family, Set<String> lit, float[] tilt) {
		this.family = family;
		this.lit = lit;
		this.tilt = tilt;
		switch (family) {
			case XBOX -> xbox();
			case XBOX_360 -> xbox360();
			case PS3 -> ps3();
			case PS4 -> ps4();
			case PS5 -> ps5();
			case NINTENDO -> nintendo();
			case GAMECUBE -> gameCube();
			case STEAM -> steam();
		}
	}

	/** Rows of colours as ARGB. */
	public int[][] pixels() { return art; }
	public Map<String, Spot> spots() { return spots; }

	private void xbox() {
		from(395, 80, 150 / 449.0);
		body = outline(395, 92, 330, 92, 314, 85, 290, 80, 262, 84, 242, 98, 228, 120, 208, 165, 190, 225, 176, 290, 171, 335, 177, 362, 194, 381, 216, 390, 232, 378,
				256, 349, 284, 316, 303, 300, 322, 297, 395, 297);
		colors(0xFF434850, 0xFF666D78, 0xFF2C3036);
		shoulders(24, 57, 29, 50, 0xFF2F3339, 0xFF555C66, 9, 10);
		shell();
		disc(x(337), y(235), 12.5, 0xFF2B2E34, RIM);
		cross(x(337), y(235), 8, 2, 0xFF4B515A, 0xFF737B87, RIM, false);
		stick(LEFT, x(281), y(161), 8.5, 11.5, WELL, CAP, CAP_LIGHT);
		stick(RIGHT, x(459), y(235), 8.5, 11.5, WELL, CAP, CAP_LIGHT);
		disc(x(396), y(117), 6, 0xFFE4E7EA, RIM);
		logo(x(396), y(117), 0xFF3E8E30);
		button("b4", x(396) - 11, y(162));
		button("b6", x(396) + 11, y(162));
		pill(x(396), y(188), 8, 4, 2, 0xFF23262B, RIM);
		face(x(512), y(162), 10.5);
	}

	private void xbox360() {
		from(1198, 92, 150 / 710.0);
		body = outline(1198, 134, 1130, 128, 1095, 102, 1050, 88, 1000, 86, 958, 96, 925, 132, 888, 200, 900, 260, 1198, 260);
		boolean[][] back = body;
		colors(0xFFC9CCD0, 0xFFEEF0F2, 0xFF9EA3AA);
		shoulders(20, 45, 26, 40, 0xFFE3E5E8, 0xFFF0F1F3, 8, 10);
		solid(back, 0xFFB4B8BE, 0xFFD4D7DB, 0xFF8E939B, RIM, 2);
		body = outline(1198, 214, 1130, 208, 1085, 190, 1045, 172, 1000, 162, 950, 166, 915, 182, 893, 208, 870, 260, 850, 330, 843, 390, 850, 430, 868, 462, 900, 482,
				935, 487, 975, 478, 1020, 455, 1060, 436, 1100, 425, 1198, 421);
		shell();
		disc(x(1090), y(374), 12.5, 0xFFB4B8BE, 0xFF6A6F77);
		cross(x(1090), y(374), 8, 2, 0xFF7C828B, 0xFFA9AEB6, RIM, false);
		disc(x(980), y(268), 14, 0xFFDFE2E5, 0xFF8E939B);
		stick(LEFT, x(980), y(270), 8.5, 10.5, WELL, 0xFF666C75, 0xFF8F959E);
		disc(x(1300), y(370), 14, 0xFFDFE2E5, 0xFF8E939B);
		stick(RIGHT, x(1300), y(370), 8.5, 10.5, WELL, 0xFF666C75, 0xFF8F959E);
		disc(x(1198), y(268), 7.5, 0xFFE9ECEE, 0xFF2B2E34);
		logo(x(1198), y(268), 0xFF5DBB2E);
		button("b4", x(1121), y(270));
		button("b6", x(1275), y(270));
		face(x(1416), y(268), 12);
	}

	private void ps3() {
		from(400, 103, 150 / 428.0);
		body = outline(400, 109, 322, 109, 308, 106, 270, 102, 232, 112, 207, 138, 198, 175, 190, 230, 186, 280, 192, 305, 210, 322, 232, 325, 255, 318, 272, 292, 288, 264,
				304, 278, 334, 287, 362, 274, 378, 254, 400, 252);
		colors(0xFF2B2E33, 0xFF4D535D, 0xFF191B1F);
		shoulders(17, 45, 21, 42, 0xFF3A3F47, 0xFF4A505A, 9, 9);
		shell();
		disc(x(269), y(174), 20, 0xFF32363C, 0xFF1D1F23);
		cross(x(269), y(174), 10, 3, 0xFF4A505A, 0xFF6D7582, RIM, true);
		disc(x(531), y(174), 20, 0xFF32363C, 0xFF1D1F23);
		face(x(531), y(174), 12);
		disc(x(333), y(240), 14.5, 0xFF24272C, RIM);
		stick(LEFT, x(333), y(240), 9.5, 12, WELL, 0xFF3F444D, 0xFF666D78);
		disc(x(467), y(240), 14.5, 0xFF24272C, RIM);
		stick(RIGHT, x(467), y(240), 9.5, 12, WELL, 0xFF3F444D, 0xFF666D78);
		small("b4", x(368), y(174), 8, 4, 1, 4, 0xFF6A7482);
		small("b6", x(432), y(174), 8, 4, 2, 4, 0xFF6A7482);
		disc(x(400), y(200), 4.5, 0xFFB9BEC6, RIM);
	}

	private void ps4() {
		from(1200, 612, 150 / 722.0);
		body = outline(1200, 626, 1085, 626, 1060, 626, 1030, 620, 1000, 612, 960, 614, 930, 626, 905, 660, 885, 720, 862, 810, 845, 900, 839, 970, 845, 1010, 870, 1040,
				915, 1052, 955, 1045, 985, 1020, 1002, 980, 1020, 925, 1034, 902, 1062, 908, 1100, 906, 1135, 889, 1200, 889);
		colors(0xFF33373E, 0xFF575E69, 0xFF1F2226);
		shoulders(20, 42, 24, 39, 0xFF454B54, 0xFF555C66, 9, 9);
		shell();
		disc(x(974), y(729), 18, 0xFF3C414A, 0xFF1F2226);
		cross(x(974), y(729), 9, 2, 0xFF23262B, 0xFF565D67, RIM, true);
		disc(x(1426), y(729), 18, 0xFF3C414A, 0xFF1F2226);
		face(x(1426), y(729), 11);
		solid(rounded(x(1084), y(626), x(1316) - x(1084), y(755) - y(626), 2.5), 0xFF24272C, 0xFF4A505A, 0xFF17191D, RIM, 1);
		disc(x(1085), y(828), 14, 0xFF292C32, RIM);
		stick(LEFT, x(1085), y(828), 9, 11.5, WELL, 0xFF4A505A, 0xFF6D7582);
		disc(x(1315), y(828), 14, 0xFF292C32, RIM);
		stick(RIGHT, x(1315), y(828), 9, 11.5, WELL, 0xFF4A505A, 0xFF6D7582);
		small("b4", x(1053), y(658), 5, 8, 2, 2, 0xFF8A929E);
		small("b6", x(1347), y(658), 5, 8, 2, 2, 0xFF8A929E);
		dots(x(1200), y(785), 0xFF14161A);
		disc(x(1200), y(833), 4.5, 0xFF565D67, RIM);
	}

	private void ps5() {
		from(390, 597, 150 / 710.0);
		body = outline(390, 597, 252, 597, 240, 603, 215, 598, 170, 598, 132, 608, 110, 628, 90, 680, 60, 790, 40, 890, 34, 960, 45, 1020, 70, 1050, 110, 1080, 130, 1090,
				148, 1060, 175, 985, 203, 918, 225, 897, 270, 893, 390, 895);
		colors(0xFFE6E9ED, WHITE, 0xFFB3B9C3);
		shoulders(20, 45, 24, 42, 0xFFD3D7DD, 0xFF474C55, 9, 9);
		shell();
		boolean[][] inner = outline(390, 715, 300, 715, 268, 712, 240, 742, 212, 800, 186, 880, 158, 970, 126, 1082, 128, 1100, 165, 1090, 390, 1000);
		solid(both(inner, body), 0xFF2C2F36, 0xFF4A4F59, 0xFF1B1D22, RIM, 3);
		boolean[][] touch = polygon(x(248), y(590), x(532), y(590), x(510), y(706), x(494), y(722), x(286), y(722), x(270), y(706));
		solid(both(touch, body), 0xFFF1F3F6, WHITE, 0xFFC9CED6, 0xFF3D7BE0, 2);
		cross(x(180), y(700), 9, 2, 0xFFC3C8D0, WHITE, 0xFF6D737D, true);
		face(x(606), y(700), 10.5);
		stick(LEFT, x(291), y(783), 9, 11.5, 0xFF111317, CAP, CAP_LIGHT);
		stick(RIGHT, x(489), y(783), 9, 11.5, 0xFF111317, CAP, CAP_LIGHT);
		small("b4", x(228), y(630), 5, 8, 2, 2, 0xFF8A929E);
		small("b6", x(552), y(630), 5, 8, 2, 2, 0xFF8A929E);
		dots(x(390), y(745), 0xFF6D737D);
		disc(x(390), y(788), 3.5, 0xFF6D737D, 0xFF14161A);
		pill(x(390), y(833), 8, 3, 1, 0xFFB9BEC6, RIM);
	}

	private void nintendo() {
		from(1200, 136, 150 / 450.0);
		body = outline(1200, 142, 1140, 138, 1105, 136, 1065, 143, 1035, 158, 1015, 185, 1000, 215, 985, 265, 977, 330, 975, 390, 982, 425, 1000, 448, 1022, 457, 1045, 440,
				1060, 405, 1075, 375, 1090, 363, 1200, 360);
		colors(0xFF3E434B, 0xFF666D78, 0xFF282B30);
		shoulders(22, 55, 26, 46, 0xFF2F3339, 0xFF50565F, 9, 9);
		shell();
		double ax = x(960), ay = y(195), bx = x(1085), by = y(366);
		boolean[][] left = polygon(ax, ay, bx, by, bx, y(480), x(950), y(480));
		tint(both(shape((px, py) -> in(left, (int) px, (int) py) || in(left, (int) (W - px), (int) py)), body), 0.45, 0xFF16181B);
		for (int i = 0; i <= 80; i++) { // the seam between the grips and the rest
			int px = (int) (ax + (bx - ax) * i / 80), py = (int) (ay + (by - ay) * i / 80);
			if (!in(body, px, py)) continue;
			set(px, py, RIM);
			set(W - 1 - px, py, RIM);
		}
		stick(LEFT, x(1068), y(222), 9, 12, WELL, CAP, CAP_LIGHT);
		stick(RIGHT, x(1266), y(284), 9, 12, WELL, CAP, CAP_LIGHT);
		cross(x(1126), y(288), 9, 2, 0xFF23262B, 0xFF565D67, RIM, false);
		button("b4", x(1200) - 20, y(188));
		button("b6", x(1200) + 19, y(188));
		pill(x(1165), y(222), 7, 7, 1.5, 0xFF23262B, RIM);
		disc(x(1235) - 0.5, y(222), 4, 0xFF23262B, RIM);
		disc(x(1235) - 0.5, y(222), 2, 0xFFB9BEC6, 0xFFB9BEC6);
		face(x(1324), y(218), 11.5);
	}

	/** Its only button behind the triggers is Z, on the right. */
	private void gameCube() {
		from(362, 616, 142 / 593.0);
		body = outline(362, 616, 290, 622, 230, 640, 190, 650, 140, 665, 100, 697, 80, 745, 82, 790, 78, 830, 70, 920, 66, 1000, 74, 1050, 95, 1071, 117, 1068, 140, 1040,
				163, 965, 180, 918, 195, 932, 215, 955, 250, 972, 290, 965, 320, 935, 333, 890, 325, 850, 302, 822, 296, 804, 318, 797, 362, 796);
		colors(0xFF514AA6, 0xFF8079D4, 0xFF37317C);
		shoulders(22, 45, 24, 43, 0xFF514AA6, 0xFFC5CAD1, 1, 13);
		spots.remove("b9");
		int z = lit.contains("b10") ? GLOW : 0xFF3E4FC4;
		solid(rounded(W - 48, y(652) - 5, 26, 6, 2.5), z, mix(z, WHITE, 0.35), 0xFF2A3590, RIM, 1);
		spots.put("b10", new Spot(W - 34, y(652) - 3, 12));
		shell();
		solid(octagon(x(182), y(757), 12.5), 0xFF3D3788, 0xFF2B2660, 0xFF6A63BE, 0xFF2B2660, 1);
		stick(LEFT, x(182), y(757), 8.5, 9.5, 0xFF2B2660, 0xFFB9BEC6, WHITE);
		cross(x(261), y(884), 8, 2, 0xFFB9BEC6, WHITE, 0xFF2B2660, false);
		solid(octagon(x(456), y(885), 11.5), 0xFF3D3788, 0xFF2B2660, 0xFF6A63BE, 0xFF2B2660, 1);
		stick(RIGHT, x(456), y(885), 7.5, 8.5, 0xFF9A7414, 0xFFE8B62C, 0xFFFFE07A);
		big("b0", x(538), y(757), 8.5, 0xFF35B095);
		big("b2", x(466), y(797), 5.5, 0xFFD23A3A);
		bean("b3", x(519), y(690), 7.5, 4.5);
		bean("b1", x(607), y(742), 4.5, 7.5);
		small("b6", x(362), y(752), 8, 8, 4, 4, 0xFFDDE0E4);
	}

	private void steam() {
		from(1200, 560, 150 / 800.0);
		body = outline(1200, 560, 1010, 560, 925, 566, 880, 592, 858, 680, 838, 790, 818, 880, 804, 970, 808, 1035, 835, 1074, 875, 1086, 912, 1066, 945, 1000, 975, 950,
				1015, 930, 1200, 926);
		colors(0xFF3A3E45, 0xFF5E6570, 0xFF24272B);
		shoulders(18, 46, 22, 40, 0xFF2F3339, 0xFF50565F, 9, 9);
		paddle("b17", x(944), y(960), 1);
		paddle("b19", x(918), y(1022), 1);
		paddle("b16", x(1456), y(960), -1);
		paddle("b18", x(1482), y(1022), -1);
		shell();
		cross(x(945), y(680), 8, 2, 0xFF1D1F23, 0xFF4D535D, RIM, false);
		face(x(1455), y(680), 10);
		stick(LEFT, x(1082), y(705), 7.5, 10, WELL, CAP, CAP_LIGHT);
		stick(RIGHT, x(1318), y(705), 7.5, 10, WELL, CAP, CAP_LIGHT);
		button("b4", x(1200) - 17, y(603));
		button("b6", x(1200) + 17, y(603));
		disc(x(1200), y(645), 5, 0xFF565D67, RIM);
		disc(x(1200) + 1, y(645) - 1, 1.6, 0xFFE4E7EA, 0xFFE4E7EA);
		for (int s : new int[] {1050, 1350}) solid(rounded(x(s) - 14, y(790), 28, 21, 3.5), 0xFF2A2D32, 0xFF1A1C1F, 0xFF474C55, RIM, 1);
		pill(x(1200), y(835), 11, 5, 2, 0xFF23262B, RIM);
		for (int i = -1; i <= 1; i++) set((int) x(1200) + i * 2, (int) y(835), 0xFFE4E7EA);
	}

	// ---- parts

	private void from(double middle, double start, double scale) {
		this.middle = middle;
		this.start = start;
		this.scale = scale;
	}

	private double x(double traced) { return W / 2.0 + (traced - middle) * scale; }
	private double y(double traced) { return TOP + (traced - start) * scale; }

	private void colors(int color, int bright, int dark) {
		this.color = color;
		this.bright = bright;
		this.dark = dark;
	}

	/** From the left half of an outline, from the top to the bottom. */
	private boolean[][] outline(double... p) {
		int n = p.length / 2;
		double[] all = new double[4 * n];
		for (int i = 0; i < n; i++) {
			all[2 * i] = x(p[2 * i]);
			all[2 * i + 1] = y(p[2 * i + 1]);
			all[4 * n - 2 - 2 * i] = W - all[2 * i];
			all[4 * n - 1 - 2 * i] = all[2 * i + 1];
		}
		return smooth(all);
	}

	private void shell() { solid(body, color, bright, dark, RIM, 5); }

	private boolean lit(String key) { return lit.contains(key) || key.equals(LEFT) && lit.contains("b7") || key.equals(RIGHT) && lit.contains("b8"); }

	private void stick(String key, double x, double y, double r, double well, int hole, int cap, int shine) {
		spots.put(key, new Spot(x, y, well));
		if (lit(key)) disc(x, y, well + 2, GLOW, GLOW);
		int side = key.equals(LEFT) ? 0 : 2;
		double cx = x + Math.round(tilt[side] * 3), cy = y + Math.round(tilt[side + 1] * 3);
		disc(x, y, well, hole, RIM);
		ball(cx, cy, r, cap, shine, mix(cap, BLACK, 0.35), RIM);
		disc(cx, cy, r * 0.55, mix(cap, BLACK, 0.18), mix(cap, BLACK, 0.35));
	}

	/** {@code split}: four buttons and not one piece. */
	private void cross(double mx, double my, int arm, int half, int fill, int shine, int edge, boolean split) {
		spots.put(PAD, new Spot(mx, my, arm));
		int cx = (int) Math.round(mx), cy = (int) Math.round(my);
		if (lit(PAD)) disc(cx + 0.5, cy + 0.5, arm + 4, GLOW, GLOW);
		for (int j = -arm - 1; j <= arm + 1; j++) for (int i = -arm - 1; i <= arm + 1; i++) {
			int a = Math.abs(i), b = Math.abs(j);
			if (Math.min(a, b) > half + 1) continue;
			boolean gap = split && (a == b || a <= 1 && b <= 1), inside = Math.min(a, b) <= half && Math.max(a, b) <= arm;
			set(cx + i, cy + j, gap || !inside ? edge : j == -arm || j == -half && a > half ? shine : fill);
		}
		int ink = mix(fill, light(fill) ? BLACK : WHITE, 0.45);
		for (int[] v : new int[][] {{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
			int tip = arm - 2;
			set(cx + v[0] * tip, cy + v[1] * tip, ink);
			for (int s = -1; s <= 1; s++) set(cx + v[0] * (tip - 1) + s * v[1], cy + v[1] * (tip - 1) + s * v[0], ink);
		}
	}

	/** The bottom, right, left and top button, this far from the middle. */
	private void face(double x, double y, double far) {
		button("b0", x, y + far);
		button("b1", x + far, y);
		button("b2", x - far, y);
		button("b3", x, y - far);
	}

	private void button(String key, double x, double y) {
		spots.put(key, new Spot(x, y, 5));
		if (lit(key)) disc(x, y, 7, GLOW, GLOW);
		int[][] a = GlyphArt.draw(key, family, true);
		int left = (int) Math.round(x - a[0].length / 2.0), top = (int) Math.round(y - 4.5);
		for (int j = 0; j < a.length; j++) for (int i = 0; i < a[j].length; i++) if (a[j][i] >>> 24 != 0) set(left + i, top + j, a[j][i]);
	}

	/** Only what is printed on a button. */
	private void print(String key, double x, double y, int ink) {
		int[][] a = GlyphArt.draw(key, family, true);
		int ground = a[1][a[0].length / 2], left = (int) Math.round(x - a[0].length / 2.0), top = (int) Math.round(y - 4.5);
		for (int j = 2; j < 7; j++) for (int i = 2; i < a[j].length - 2; i++)
			if (a[j][i] >>> 24 != 0 && a[j][i] != ground && a[j][i] != 0xFF111111) set(left + i, top + j, ink);
	}

	/** One with nothing printed on it. */
	private void small(String key, double x, double y, double w, double h, double r, double half, int fill) {
		spots.put(key, new Spot(x, y, half));
		if (lit(key)) pill(x, y, w + 4, h + 4, r + 1.5, GLOW, GLOW);
		pill(x, y, w, h, r, fill, RIM);
	}

	private void big(String key, double x, double y, double r, int fill) {
		spots.put(key, new Spot(x, y, r));
		if (lit(key)) disc(x, y, r + 2, GLOW, GLOW);
		ball(x, y, r, fill, mix(fill, WHITE, 0.4), mix(fill, BLACK, 0.3), RIM);
		print(key, x, y, WHITE);
	}

	private void bean(String key, double x, double y, double a, double b) {
		spots.put(key, new Spot(x, y, a));
		double cos = Math.cos(0.3), sin = Math.sin(0.3);
		int fill = lit(key) ? GLOW : 0xFFC5CAD1;
		solid(shape((px, py) -> Math.hypot(((px - x) * cos - (py - y) * sin) / a, ((px - x) * sin + (py - y) * cos) / b) <= 1), fill, WHITE, mix(fill, BLACK, 0.3), RIM, 1);
		print(key, x, y, 0xFF2B2E34);
	}

	/** On the back. It shows at the inner side of the grip. */
	private void paddle(String key, double x, double y, int side) {
		spots.put(key, new Spot(x, y, 5));
		pill(x + side * 3, y, 8, 8, 2, lit(key) ? GLOW : 0xFF7A828E, RIM);
	}

	private static boolean[][] octagon(double x, double y, double r) {
		double[] p = new double[16];
		for (int i = 0; i < 8; i++) {
			p[2 * i] = x + r * Math.cos(Math.PI / 8 + i * Math.PI / 4);
			p[2 * i + 1] = y + r * Math.sin(Math.PI / 8 + i * Math.PI / 4);
		}
		return polygon(p);
	}

	/** The speaker of a PlayStation controller. */
	private void dots(double x, double y, int ink) {
		for (int j = 0; j < 2; j++) for (int i = 0; i < 5 - j; i++) set((int) Math.round(x - (4 - j) + 2 * i - 0.5), (int) Math.round(y) + 2 * j, ink);
	}

	/** The two curves in the middle of an Xbox controller. */
	private void logo(double x, double y, int ink) {
		int cx = (int) Math.floor(x), cy = (int) Math.floor(y);
		for (int i = -3; i <= 3; i++) for (int s = -1; s <= 1; s += 2) set(cx + i, cy + s * Math.abs(i), ink);
	}

	/**
	 * Triggers and the buttons before them, which stick out above the body and follow its edge.
	 *
	 * @param a from where to {@code b} the button goes on the left side; {@code ta} and {@code tb} the same for the trigger
	 * @param height of the button, and {@code more} what the trigger has above that
	 */
	private void shoulders(int a, int b, int ta, int tb, int button, int trigger, int height, int more) {
		int[] top = top(body);
		for (boolean left : new boolean[] {true, false}) {
			int level = H;
			for (int x = ta; x <= tb; x++) {
				int t = top[left ? x : W - 1 - x];
				if (t >= 0) level = Math.min(level, t + 1);
			}
			String key = left ? "a4+" : "a5+";
			int fill = lit(key) ? GLOW : trigger;
			int[] box = shoulder(top, left, ta, tb, level, height + more, 4, fill);
			double x = (box[0] + box[1]) / 2.0;
			spots.put(key, new Spot(x, box[2] + more / 2.0 + 0.5, (box[1] - box[0]) / 2.0));
			print(key, x, box[2] + Math.min(more, 10) / 2.0 + 1, light(fill) ? 0xFF1C1C1C : WHITE);

			key = left ? "b9" : "b10";
			fill = lit(key) ? GLOW : button;
			box = shoulder(top, left, a, b, -1, height, 2, fill);
			x = (box[0] + box[1]) / 2.0;
			int at = (int) x;
			spots.put(key, new Spot(x, top[at] - height / 2.0, (box[1] - box[0]) / 2.0));
			// On a slope the letters go up, clear of the body.
			int up = Math.min(2, (Math.abs(top[at + 4] - top[at - 4]) + 1) / 3);
			if (family != Family.GAMECUBE) print(key, at + 0.5, top[at] - height / 2.0 - up, light(fill) ? 0xFF1C1C1C : WHITE);
		}
	}

	/** Returns its left, right and top. {@code level}: where its foot is, or -1 to follow the body. */
	private int[] shoulder(int[] top, boolean left, int from, int to, int level, int height, int round, int fill) {
		boolean[][] s = new boolean[H][W];
		int[] box = {W, 0, H};
		for (int i = 0; i <= to - from; i++) {
			int x = left ? from + i : W - 1 - from - i;
			if (top[x] < 0) continue;
			int side = Math.min(i, to - from - i), cut = round == 4 ? (int) Math.round(Math.max(0, 4 - side) * 1.1 + (side < 1 ? 2 : 0)) : Math.max(0, round - side);
			int y = Math.max(0, (level < 0 ? top[x] : level) - height + cut);
			for (int j = y; j < Math.max(y + 1, top[x] + 4); j++) s[j][x] = true;
			box[0] = Math.min(box[0], x);
			box[1] = Math.max(box[1], x + 1);
			box[2] = Math.min(box[2], y);
		}
		solid(s, fill, mix(fill, WHITE, 0.3), mix(fill, BLACK, 0.3), RIM, 2);
		return box;
	}
}
