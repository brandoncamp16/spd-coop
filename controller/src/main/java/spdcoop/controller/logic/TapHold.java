package spdcoop.controller.logic;

/** A button that does one thing when it is tapped and another when it is held. A tap counts as it is let go. */
public final class TapHold {
	public enum Did { NOTHING, TAP, HOLD }

	/** Seconds until it counts as held. */
	static final float HOLD = 0.35f;

	/** How long it has been down, or -1 when it is up or has done its work. */
	private float down = -1;

	public void press() { down = 0; }
	/** Whatever the button was going to do is off. */
	public void forget() { down = -1; }

	/** Called every frame, after {@link #press}. {@code held}: it is down now. */
	public Did frame(boolean held, float seconds) {
		if (down < 0) return Did.NOTHING;
		if (held && (down += seconds) < HOLD) return Did.NOTHING;
		down = -1;
		return held ? Did.HOLD : Did.TAP;
	}
}
