package spdcoop.realtime.logic;

/** When a hero has to look again who is in sight: whenever anything there has changed, and else once a turn, as in the original. */
public final class Glance {
	private static final float TURN = 1;

	private long sum, was;
	private float at = Float.NEGATIVE_INFINITY;

	public void begin() { sum = 0; }

	/** Somebody is there. In which order they are named does not matter. */
	public void add(int who, int where, int how) {
		long k = ((long) who << 32 ^ (long) where << 8 ^ how) * 0x9E3779B97F4A7C15L;
		sum += (k ^ k >>> 29) * 0xBF58476D1CE4E5B9L;
	}

	/** Whether it is time to look, which is then taken as done. */
	public boolean due(float now) {
		if (sum == was && now >= at && now < at + TURN) return false;
		was = sum;
		at = now;
		return true;
	}
}
