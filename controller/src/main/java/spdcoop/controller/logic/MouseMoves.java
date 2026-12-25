package spdcoop.controller.logic;

/** Tells a mouse that somebody moves from one that trembles, or that the game moved itself. */
public final class MouseMoves {
	/** How far it has to go in how many seconds, and how long nothing counts after the controller was used or the game moved the mouse. */
	private static final float FAR = 2, WITHIN = 0.5f, AFTER = 0.1f;

	private float x, y, gone, time, quiet = AFTER;
	private boolean known;

	/** The controller is being used now. */
	public void pad() { jumped(); }

	/** The game itself puts the mouse elsewhere, so where it was means nothing any more. */
	public void jumped() {
		quiet = 0;
		known = false;
	}

	/** Called every frame. */
	public void frame(float seconds) {
		quiet += seconds;
		if ((time += seconds) < WITHIN) return;
		time = gone = 0;
	}

	/** Whether the controller was in use just now. Some of them also press keys and move the mouse. */
	public boolean busy() { return quiet < AFTER; }

	/** The mouse is here now. True if it was meant. */
	public boolean meant(float toX, float toY) {
		if (busy()) return false;
		if (!known) time = gone = 0; // where it is means nothing yet, only where it goes
		else gone += Math.abs(toX - x) + Math.abs(toY - y);
		known = true;
		x = toX;
		y = toY;
		return gone >= FAR;
	}
}
