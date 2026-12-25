package spdcoop.quickslots;

import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import spdcoop.base.ui.SlotBar;

/** How much of the screen's width the quickslots can have. */
public final class SlotRoom {
	/** How wide the toolbar's three buttons are together, and the status pane beside it on the larger interface sizes. */
	public static final int BUTTONS = 64;
	private static final int STATUS = 164;

	private SlotRoom() {}

	public static float free() { return PixelScene.uiCamera.width - BUTTONS - (SPDSettings.interfaceSize() > 0 ? STATUS : 0); }

	/** Chooses how many slots there are, for a player who has not. */
	public static void begin() { if (QuickSlot.SIZE > SlotBar.USUAL && PixelScene.uiCamera != null) SlotBar.begin(free()); }
}
