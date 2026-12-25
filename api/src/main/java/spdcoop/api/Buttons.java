package spdcoop.api;

import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.watabou.input.GameAction;
import com.watabou.input.KeyBindings;
import java.util.function.Function;

/** What the player's own buttons are called, for texts that tell them what to press. */
public final class Buttons {
	public enum What { MOVE, CURSOR, SELECT, BACK, ATTACK, HEAL, RANGED, MODE, ABILITY, INVENTORY, QUICK_MENU, QUICKSLOT, PAUSE, JOURNAL, WAIT, CHAT }

	private static final String HOLD = "hold ";

	/** Set by the controller mod: the name on the controller, after "hold " if a tap does something else. Null while none is in use, and empty if no button does it. */
	public static Function<What, String> pad = what -> null;

	private Buttons() {}

	/** Whether a controller is in use. */
	public static boolean onPad() { return pad.apply(What.SELECT) != null; }

	/** The button on the controller, or else the key, in the colour for names. */
	public static String name(What what, String key) {
		String its = pad.apply(what);
		if (its == null || its.isEmpty()) its = key;
		return "_" + (its.startsWith(HOLD) ? its.substring(HOLD.length()) : its) + "_";
	}

	/** The same as something to do: "press A" or "hold Menu". */
	public static String press(What what, String key) {
		String its = pad.apply(what);
		return (its != null && its.startsWith(HOLD) ? HOLD : "press ") + name(what, key);
	}

	public static String key(GameAction action) { return KeyBindings.getKeyName(KeyBindings.getFirstKeyForAction(action, false)); }

	/** How to walk. */
	public static String moving() {
		String its = pad.apply(What.MOVE);
		return its != null && !its.isEmpty() ? "the _" + its + "_"
				: "_" + key(SPDAction.N) + "_, _" + key(SPDAction.W) + "_, _" + key(SPDAction.S) + "_ and _" + key(SPDAction.E) + "_, or click on the floor";
	}
}
