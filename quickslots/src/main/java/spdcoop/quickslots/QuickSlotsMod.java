package spdcoop.quickslots;

import com.badlogic.gdx.Input;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.watabou.input.GameAction;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import net.fabricmc.api.ModInitializer;

/**
 * Makes room for twice the quickslots. The player says how many of the extra ones the toolbar shows, none to begin with. The size is raised here, before
 * any class that makes arrays of that size loads, and the extra six get the keys 7, 8, 9, 0, - and =. The game
 * zooms with the last two, so that moves to [ and ], and to - and + on the number pad.
 */
public final class QuickSlotsMod implements ModInitializer {

	/** The actions for slots seven to twelve, in order. */
	private static final GameAction[] EXTRA = new GameAction[6];

	@Override
	public void onInitialize() {
		if (QuickSlot.SIZE >= 12) return;
		QuickSlot.SIZE = 12;
		SPDAction.getDefaults(); // the game's own actions register first, and keep their places in the list
		for (int i = 6; i < 12; i++) EXTRA[i - 6] = new QuickSlotAction("quickslot_" + (i + 1));
		// The game keeps its default keys in a private map that getDefaults() only copies, so the new
		// keys go in by reflection, before any scene has read the defaults.
		try {
			Field defaults = SPDAction.class.getDeclaredField("defaultBindings");
			defaults.setAccessible(true);
			@SuppressWarnings("unchecked")
			LinkedHashMap<Integer, GameAction> map = (LinkedHashMap<Integer, GameAction>) defaults.get(null);
			map.put(Input.Keys.NUM_7, EXTRA[0]);
			map.put(Input.Keys.NUM_8, EXTRA[1]);
			map.put(Input.Keys.NUM_9, EXTRA[2]);
			map.put(Input.Keys.NUM_0, EXTRA[3]);
			map.put(Input.Keys.MINUS, EXTRA[4]);
			map.put(Input.Keys.EQUALS, EXTRA[5]);
			map.put(Input.Keys.LEFT_BRACKET, SPDAction.ZOOM_OUT);
			map.put(Input.Keys.RIGHT_BRACKET, SPDAction.ZOOM_IN);
			map.put(Input.Keys.NUMPAD_SUBTRACT, SPDAction.ZOOM_OUT);
			map.put(Input.Keys.NUMPAD_ADD, SPDAction.ZOOM_IN);
		} catch (ReflectiveOperationException e) {
			// No default keys then; the slots can still be given one in Key Bindings.
		}
	}

	/** The action for quickslot {@code slot}, counted from 0, or null for the game's own six. */
	public static GameAction action(int slot) {
		return slot >= 6 && slot < EXTRA.length + 6 ? EXTRA[slot - 6] : null;
	}
}