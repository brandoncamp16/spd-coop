package spdcoop.api;

/** Sounds that belong to another player on this computer, who is on another floor than the one on this screen. */
public final class Elsewhere {
	private Elsewhere() {}

	/** Set while such a sound is played. Nothing that goes by what is on this screen should replace it. */
	public static boolean sounds;
}
