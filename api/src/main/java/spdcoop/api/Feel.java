package spdcoop.api;

/** What the player feels in their hands. Set by whoever drives the controller; without one nothing happens. */
public final class Feel {
	/** What was asked for does not work: nothing left of it, or something is in the way. */
	public static Runnable refused = () -> {};

	private Feel() {}
}
