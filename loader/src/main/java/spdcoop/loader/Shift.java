package spdcoop.loader;

import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Whether Shift is held right now, wherever the keyboard goes. Java only knows about keys pressed in its own windows. */
final class Shift {
	private static final int KEY = 0x10, HELD = 0x8000;
	private static final long FLAG = 0x20000;

	private static BooleanSupplier ask;

	private Shift() {}

	static boolean held() {
		try {
			if (ask == null) ask = system();
			return ask.getAsBoolean();
		} catch (LinkageError | RuntimeException e) {
			System.err.println("Cannot ask for the Shift key: " + e);
			ask = () -> false;
			return false;
		}
	}

	private static BooleanSupplier system() {
		String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
		if (os.startsWith("windows")) {
			Function f = NativeLibrary.getInstance("user32").getFunction("GetAsyncKeyState");
			return () -> (f.invokeInt(new Object[] {KEY}) & HELD) != 0;
		}
		if (os.startsWith("mac")) {
			Function f = NativeLibrary.getInstance("ApplicationServices").getFunction("CGEventSourceFlagsState");
			return () -> (f.invokeLong(new Object[] {0}) & FLAG) != 0;
		}
		return () -> false; // the start window hears it
	}
}
