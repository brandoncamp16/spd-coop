package spdcoop.realtime.logic;

/** Notices movement keys, or a stick, going down and up, and which way the last press meant. */
public final class KeyTaps {
	private int[] wereX = {}, wereY = {};
	private int x, y;
	private boolean waiting, released;

	/** The direction of each key held now, 0 and 0 for none. Returns whether another one just went down. */
	public boolean update(int[] dx, int[] dy) {
		int fresh = -1, sumX = 0, sumY = 0;
		boolean any = false;
		for (int i = 0; i < dx.length; i++) {
			if (dx[i] == 0 && dy[i] == 0) continue;
			any = true;
			sumX += dx[i];
			sumY += dy[i];
			if (!was(dx[i], dy[i])) fresh = i;
		}
		if (wereX.length != dx.length) {
			wereX = new int[dx.length];
			wereY = new int[dx.length];
		}
		System.arraycopy(dx, 0, wereX, 0, dx.length);
		System.arraycopy(dy, 0, wereY, 0, dy.length);
		released = waiting && !any;
		if (fresh < 0) return false;
		// Two keys together mean the way between them; two opposite ones, the newer.
		boolean opposite = sumX == 0 && sumY == 0;
		x = Integer.signum(opposite ? dx[fresh] : sumX);
		y = Integer.signum(opposite ? dy[fresh] : sumY);
		waiting = true;
		return true;
	}

	private boolean was(int dx, int dy) {
		for (int i = 0; i < wereX.length; i++) if (wereX[i] == dx && wereY[i] == dy) return true;
		return false;
	}

	/** The last press was acted on. */
	public void served() { waiting = false; }

	/** Whether every key is up again and nobody acted on the last press. Says so once. */
	public boolean missed() {
		if (!released) return false;
		waiting = released = false;
		return true;
	}

	public int x() { return x; }
	public int y() { return y; }

	/** Keys that are down now are old when we look again. */
	public void clear() { waiting = released = false; }
}
