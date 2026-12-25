package spdcoop.api;

/** Marks what a controller's frame begins on in a window, instead of on whatever is at the top left. */
public interface MainButton {
	/** Only while there is no better one, because that cannot be pressed yet. */
	default boolean second() { return false; }
}
