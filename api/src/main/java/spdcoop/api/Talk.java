package spdcoop.api;

import java.util.function.BooleanSupplier;

/** The chat with the other players, for whoever opens it without a key. */
public final class Talk {
	private Talk() {}

	/** Set by the co-op mod. Whether there is anybody to write to. */
	public static BooleanSupplier company = () -> false;
	/** Set by the co-op mod, and null without it. Opens the chat over the dungeon. */
	public static Runnable open;
}
