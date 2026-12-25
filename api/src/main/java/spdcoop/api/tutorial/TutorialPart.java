package spdcoop.api.tutorial;

import java.util.List;

/**
 * What one mod teaches. A mod names its own class for the entry point {@link #ENTRY} in its fabric.mod.json, and
 * needs to know nothing about the others: what is not installed is not taught.
 */
public interface TutorialPart {
	String ENTRY = "spdcoop-tutorial";

	/** The mod's name, and in a sentence what it changes. */
	String name();
	String news();

	/** Parts with a lower number come first where the mods are listed. */
	default int order() { return 100; }

	/** The mod changes how the game is played, so the player is asked whether they want the tutorial. */
	default boolean asks() { return false; }

	/** What there is to learn. The player is asked again when something new is among it, such as a controller that was not there before. */
	default List<String> topics() { return List.of(name()); }

	/** What to call these lessons if they also make sense without all the others, or null. The player can choose then. */
	default String alone() { return null; }

	/** To be done in the practice room. The lessons of all mods are mixed, by their own numbers. */
	default List<Lesson> lessons() { return List.of(); }

	/** To be read in the journal at any time. */
	default List<GuidePage> pages() { return List.of(); }

	/** For the first time something matters in a real game. */
	default List<Tip> tips() { return List.of(); }

	/** The practice begins or ends: a chance to keep the player's own settings safe. */
	default void begins() {}
	default void ends() {}
}
