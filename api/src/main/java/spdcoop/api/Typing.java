package spdcoop.api;

import com.watabou.noosa.TextInput;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Writing without a keyboard. */
public final class Typing {
	private Typing() {}

	/** Set by the controller mod. Shows its keyboard for this field if a controller is in use. */
	public static Consumer<TextInput> ask = field -> { };
	/** Set by the controller mod. Whether that keyboard is on the screen. */
	public static BooleanSupplier open = () -> false;
}
