package spdcoop.controller.logic;

import java.util.Arrays;

/**
 * Draws simple shapes into rows of colours, with an outline and light from above. A shape is the pixels in it.
 * Written out here because the Java that comes with the game may not have the usual classes for it.
 */
class PadShapes {
	static final int W = 156, H = 136;
	/** Whatever is lit up. */
	static final int GLOW = 0xFFFFE070;
	static final int RIM = 0xFF101216;

	/** Colours as ARGB, row by row; 0 is see-through. */
	final int[][] art = new int[H][W];

	interface Inside { boolean at(double x, double y); }

	static boolean[][] shape(Inside in) {
		boolean[][] s = new boolean[H][W];
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) s[y][x] = in.at(x + 0.5, y + 0.5);
		return s;
	}

	static boolean[][] both(boolean[][] a, boolean[][] b) {
		boolean[][] s = new boolean[H][W];
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) s[y][x] = a[y][x] && b[y][x];
		return s;
	}

	/** What is inside these corners: x and y in turn. */
	static boolean[][] polygon(double... p) {
		int n = p.length / 2;
		return shape((x, y) -> {
			boolean in = false;
			for (int i = 0, j = n - 1; i < n; j = i++) {
				double ay = p[2 * i + 1], by = p[2 * j + 1];
				if (ay > y != by > y && x < (p[2 * j] - p[2 * i]) * (y - ay) / (by - ay) + p[2 * i]) in = !in;
			}
			return in;
		});
	}

	/** The same with a smooth line through all of the corners. */
	static boolean[][] smooth(double... p) {
		int n = p.length / 2, steps = 12;
		double[] out = new double[n * steps * 2];
		for (int i = 0; i < n; i++) {
			int before = Math.floorMod(i - 1, n), next = (i + 1) % n, after = (i + 2) % n;
			for (int s = 0; s < steps; s++) for (int d = 0; d < 2; d++) {
				double a = p[2 * i + d], b = p[2 * next + d], t = s / (double) steps, u = 1 - t;
				double c1 = a + (b - p[2 * before + d]) / 7, c2 = b - (p[2 * after + d] - a) / 7;
				out[2 * (i * steps + s) + d] = u * u * u * a + 3 * u * u * t * c1 + 3 * u * t * t * c2 + t * t * t * b;
			}
		}
		return polygon(out);
	}

	static boolean[][] rounded(double left, double top, double w, double h, double r) {
		return shape((x, y) -> {
			if (x < left || y < top || x >= left + w || y >= top + h) return false;
			double dx = Math.max(Math.max(left + r - x, x - (left + w - r)), 0), dy = Math.max(Math.max(top + r - y, y - (top + h - r)), 0);
			return r == 0 || dx * dx + dy * dy <= r * r;
		});
	}

	static boolean in(boolean[][] s, int x, int y) { return x >= 0 && y >= 0 && x < W && y < H && s[y][x]; }

	final void set(int x, int y, int color) { if (x >= 0 && y >= 0 && x < W && y < H) art[y][x] = color; }

	static int mix(int a, int b, double part) {
		int out = 0xFF000000;
		for (int s = 0; s < 24; s += 8) out |= (int) ((a >> s & 255) * (1 - part) + (b >> s & 255) * part) << s;
		return out;
	}

	static boolean light(int color) { return (color >> 8 & 255) > 128; }

	/** Fills a shape in a few flat tones, lit from above. {@code deep}: how far in from the edge the tones go. */
	final void solid(boolean[][] s, int color, int bright, int dark, int edge, int deep) {
		int[][] sum = new int[H + 1][W + 1]; // to pass over the middle quickly
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) sum[y + 1][x + 1] = sum[y][x + 1] + sum[y + 1][x] - sum[y][x] + (s[y][x] ? 1 : 0);
		int far = deep + 1, all = (2 * far + 1) * (2 * far + 1);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
			if (!s[y][x]) continue;
			if (x >= far && y >= far && x + far < W && y + far < H
					&& sum[y + far + 1][x + far + 1] - sum[y - far][x + far + 1] - sum[y + far + 1][x - far] + sum[y - far][x - far] == all) {
				art[y][x] = color;
				continue;
			}
			double best = 99, nx = 0, ny = 0;
			for (int j = -far; j <= far; j++) for (int i = -far; i <= far; i++) {
				if (in(s, x + i, y + j)) continue;
				double r = Math.hypot(i, j), weight = 1 / (r * r * r);
				best = Math.min(best, r);
				nx += i * weight;
				ny += j * weight;
			}
			int c = color;
			double length = Math.hypot(nx, ny);
			if (best < 1.1) c = edge;
			else if (best <= deep && length > 0) {
				double up = -ny / length * 0.85 - nx / length * 0.3;
				if (up > 0.35) c = mix(color, bright, best < 2.3 ? 1 : 0.5);
				else if (up < -0.35) c = mix(color, dark, best < 2.3 ? 1 : 0.55);
			}
			art[y][x] = c;
		}
	}

	final void solid(boolean[][] s, int color, int edge) { solid(s, color, mix(color, 0xFFFFFFFF, 0.25), mix(color, 0xFF000000, 0.25), edge, 1); }

	final void disc(double x, double y, double r, int fill, int edge) { ball(x, y, r, fill, fill, fill, edge); }

	/** Round, with a bright line at the top left and a dark one at the bottom right. */
	final void ball(double x, double y, double r, int fill, int bright, int dark, int edge) {
		for (int j = (int) (y - r - 1); j <= y + r + 1; j++) for (int i = (int) (x - r - 1); i <= x + r + 1; i++) {
			double a = i + 0.5 - x, b = j + 0.5 - y, d = Math.hypot(a, b), down = b * 0.85 + a * 0.3;
			if (d <= r) set(i, j, d > r - 1.1 ? edge : d > r - 2.2 && down < -r * 0.35 ? bright : d > r - 2.2 && down > r * 0.35 ? dark : fill);
		}
	}

	/** A small button that is longer than it is high, or the other way round, around this point. */
	final void pill(double x, double y, double w, double h, double r, int fill, int edge) { solid(rounded(x - w / 2, y - h / 2, w, h, r), fill, edge); }

	/** Mixes a colour into a part of what is there, but not into outlines. */
	final void tint(boolean[][] s, double part, int color) {
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (s[y][x] && art[y][x] != RIM) art[y][x] = mix(art[y][x], color, part);
	}

	/** The highest row of a shape in every column, or -1. */
	static int[] top(boolean[][] s) {
		int[] top = new int[W];
		Arrays.fill(top, -1);
		for (int x = 0; x < W; x++) for (int y = 0; y < H && top[x] < 0; y++) if (s[y][x]) top[x] = y;
		return top;
	}
}
