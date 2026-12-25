package spdcoop.api;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Who has which controller when several people play on one computer. The controller mod reads them all in the
 * first player's window; the multiplayer mod says whose they are and hands each other window its own.
 */
public final class LocalPads {
	/**
	 * A controller and what is pushed on it. {@code profile}, {@code family} and {@code known} say which buttons it has.
	 *
	 * @param id     its number for as long as it is plugged in
	 * @param inputs how far each input is pushed, from 0 to 1, by its name in the button map
	 * @param plain  what is down, by the names that these inputs have on a usual controller
	 */
	public record Pad(int id, String name, String profile, String family, boolean known, Map<String, Float> inputs, java.util.Set<String> plain) {}

	public interface Rumble { void shake(int id, float strength, int milliseconds); }

	/** For {@link #mine}: whichever was used last, or none at all. */
	public static final int ANY = -1, NONE = -2;

	private LocalPads() {}

	/** Set by the controller mod: all that are plugged in. */
	public static Supplier<List<Pad>> all = List::of;
	/** Set by the controller mod: the number of the one in use, or {@link #NONE}. */
	public static Supplier<Integer> current = () -> NONE;
	/** Set by the controller mod: shakes one of them. */
	public static Rumble rumble = (id, strength, ms) -> { };

	/** Set by the controller mod: what is printed on this button of it, where the button goes by the name it has on a usual controller. */
	public static java.util.function.BiFunction<Pad, String, String> named = (pad, button) -> button;

	/** The controller this window's player has. */
	public static int mine = ANY;
	/** A window reads all of them by itself for now, and they do nothing else. */
	public static BooleanSupplier taken = () -> false;
	/** In a window of another player: the controller that was handed to it, or null while there is none. Null itself everywhere else. */
	public static Supplier<Pad> handed;
	/** In such a window: tells the first one to shake it. */
	public static Rumble shake = (id, strength, ms) -> { };
	/** Whether the players look at these windows, whichever of them is in front. Null while there is only one. */
	public static BooleanSupplier front;
}
