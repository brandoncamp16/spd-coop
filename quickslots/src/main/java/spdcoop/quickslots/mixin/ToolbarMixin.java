package spdcoop.quickslots.mixin;

import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Toolbar;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.SlotBar;
import spdcoop.quickslots.ButtonPiece;
import spdcoop.quickslots.SlotRoom;

/**
 * Gives the toolbar the extra quickslots the player has asked for, stacked in rows or in one long row, and makes
 * the search, wait and inventory buttons as tall as the rows. Without extra ones it is the game's own toolbar.
 * The game knows six slots in one row; this mod's entry point raises {@link QuickSlot#SIZE} before anything is built.
 */
@Mixin(Toolbar.class)
public abstract class ToolbarMixin extends Component {
	/** The buttons' height in the game, what each further row of slots adds, and how wide the three buttons are together. */
	@Unique private static final int spdcoop$LOW = 26, spdcoop$ROW = 24, spdcoop$BUTTONS = SlotRoom.BUTTONS;

	// The toolbar's buttons and the slots' hidden helpers, reached by reflection because their types
	// are private inner classes.
	@Unique private static boolean spdcoop$tried;
	@Unique private static Field spdcoop$fieldQuick, spdcoop$fieldWait, spdcoop$fieldSearch, spdcoop$fieldInventory,
			spdcoop$fieldSwap, spdcoop$fieldBase;
	@Unique private static Method spdcoop$frame, spdcoop$border, spdcoop$enable;
	@Unique private static boolean spdcoop$wheelTried;
	@Unique private static Method spdcoop$wheelOn;

	/** The middle and foot of each stretched button's background; its own picture keeps the top edge. */
	@Unique private List<ButtonPiece> spdcoop$pieces;

	@Inject(method = "createChildren", at = @At("TAIL"))
	private void spdcoop$addPieces(CallbackInfo ci) {
		if (QuickSlot.SIZE <= 6) return;
		SlotRoom.begin();
		spdcoop$reflect();
		if (spdcoop$frame == null) return;
		spdcoop$pieces = new ArrayList<>();
		try {
			spdcoop$addPieces(spdcoop$fieldWait, 24, 20);
			spdcoop$addPieces(spdcoop$fieldSearch, 44, 20);
			spdcoop$addPieces(spdcoop$fieldInventory, 0, 24);
		} catch (ReflectiveOperationException e) {
			spdcoop$frame = null; // leave the toolbar as the game built it
		}
	}

	/** The edges, two pixels each, stay as they are; only the plain part between them is stretched. */
	@Unique
	private void spdcoop$addPieces(Field button, int fx, int fw) throws ReflectiveOperationException {
		Button b = (Button) button.get(this);
		Image base = (Image) spdcoop$fieldBase.get(b);
		ButtonPiece middle = new ButtonPiece(b, base, fx, 2, fw, spdcoop$LOW - 4);
		ButtonPiece foot = new ButtonPiece(b, base, fx, spdcoop$LOW - 2, fw, 2);
		for (ButtonPiece piece : new ButtonPiece[] {middle, foot}) {
			piece.visible = false;
			b.add(piece);
			b.sendToBack(piece); // so that the icon stays on top
			spdcoop$pieces.add(piece);
		}
	}

	/** Makes the toolbar as high as its rows before the game places anything. Its bottom stays where it was. */
	@Inject(method = "layout", at = @At("HEAD"))
	private void spdcoop$heighten(CallbackInfo ci) {
		if (QuickSlot.SIZE <= 6 || spdcoop$frame == null || spdcoop$pieces == null) return;
		int rows = spdcoop$plain() ? 1 : SlotBar.rows(SlotBar.count(), spdcoop$columns());
		int want = spdcoop$LOW + spdcoop$ROW * (rows - 1);
		if (height == want) return;
		try {
			spdcoop$size(spdcoop$fieldWait, 24, 20, want);
			spdcoop$size(spdcoop$fieldSearch, 44, 20, want);
			spdcoop$size(spdcoop$fieldInventory, 0, 24, want);
		} catch (ReflectiveOperationException e) {
			return;
		}
		for (int i = 0; i < spdcoop$pieces.size(); i++) {
			ButtonPiece piece = spdcoop$pieces.get(i);
			piece.visible = rows > 1;
			if (i % 2 == 0) piece.stretch(2, want - 4);
			else piece.stretch(want - 2, 2);
		}
		y += height - want;
		height = want;
	}

	@Unique
	private void spdcoop$size(Field button, int fx, int fw, int tall) throws ReflectiveOperationException {
		Button b = (Button) button.get(this);
		((Image) spdcoop$fieldBase.get(b)).frame(fx, 0, fw, tall > spdcoop$LOW ? 2 : spdcoop$LOW);
		b.setSize(fw, tall);
	}

	/** The game's own row is right as it is. */
	@Unique
	private static boolean spdcoop$plain() { return SlotBar.extra() == 0 || spdcoop$wheel(); }

	@Unique
	private static int spdcoop$columns() {
		float screen = PixelScene.uiCamera.width;
		int usual = 4 + (screen > 152 ? 1 : 0) + (screen > 170 ? 1 : 0); // as the game counts them
		return SlotBar.columns(SlotBar.count(), usual, SlotRoom.free(), SlotBar.inOneRow());
	}

	/**
	 * Places all the slots anew, once the game has put its buttons in their places. Every row begins at those
	 * buttons, so a last row that is not full leaves no hole beside them.
	 */
	@Inject(method = "layout", at = @At("RETURN"))
	private void spdcoop$rows(CallbackInfo ci) {
		if (QuickSlot.SIZE <= 6 || spdcoop$frame == null || spdcoop$plain()) return;
		try {
			spdcoop$place((Object[]) spdcoop$fieldQuick.get(this), (Button) spdcoop$fieldInventory.get(this),
					(Button) spdcoop$fieldSearch.get(this), (Button) spdcoop$fieldWait.get(this), (Button) spdcoop$fieldSwap.get(this));
		} catch (ReflectiveOperationException e) {
			// The game's own six are where it put them.
		}
	}

	@Unique
	private void spdcoop$place(Object[] slots, Button bag, Button search, Button wait, Button swap) throws ReflectiveOperationException {
		int count = SlotBar.count(), columns = spdcoop$columns();
		boolean large = SPDSettings.interfaceSize() > 0, flip = !large && SPDSettings.flipToolbar();
		swap.visible = swap.active = false; // every slot is there, so there is nothing to swap
		swap.setPos(0, PixelScene.uiCamera.height);
		float wide = 18 * columns + 3, edge;
		if (large) {
			edge = search.left();
		} else {
			// As if the toolbar was not flipped; that comes last.
			float least = 0;
			if (Toolbar.Mode.CENTER.name().equals(SPDSettings.toolbarMode())) {
				edge = PixelScene.align((width - spdcoop$BUTTONS - wide) / 2) + wide;
				float at = edge;
				for (Button b : new Button[] {bag, search, wait}) {
					b.setPos(flip ? width - at - b.width() : at, b.top());
					at += b.width();
				}
			} else {
				edge = flip ? width - bag.right() : bag.left();
				if (Toolbar.Mode.SPLIT.name().equals(SPDSettings.toolbarMode())) least = flip ? width - search.left() : search.right();
			}
			if (edge - wide < least) edge += (least - edge + wide) / 2; // too narrow: over the buttons on both sides alike
		}
		for (int first = 0; first < count; first += columns) {
			int many = Math.min(columns, count - first);
			float x = edge, y = this.y + 2 + spdcoop$ROW * (first / columns);
			for (int k = 0; k < many; k++) { // away from the buttons
				Button slot = (Button) slots[large ? first + many - 1 - k : first + k];
				boolean near = k == 0, far = k == many - 1;
				boolean left = flip ? near && !far : far, right = !left && (flip ? far : near);
				int fw = left ? 20 : right ? 19 : 18;
				spdcoop$frame.invoke(slot, left ? 86 : right ? 106 : 88, 0, fw, 24);
				spdcoop$border.invoke(slot, left ? 2 : 0, right ? 2 : 1);
				x -= fw;
				slot.setPos(flip ? width - x - fw : x, y);
				slot.visible = true; // before enabling, which looks at it
				spdcoop$enable.invoke(slot, wait.active);
			}
		}
		QuickSlotButton.lastVisible = count;
	}

	/** The controller's wheel takes the slots' place when the player has chosen it. */
	@Unique
	private static boolean spdcoop$wheel() {
		if (!spdcoop$wheelTried) {
			spdcoop$wheelTried = true;
			try {
				spdcoop$wheelOn = Class.forName("spdcoop.controller.PadSettings").getDeclaredMethod("wheel");
				spdcoop$wheelOn.setAccessible(true);
			} catch (ReflectiveOperationException e) {
				spdcoop$wheelOn = null;
			}
		}
		if (spdcoop$wheelOn == null) return false;
		try {
			return (boolean) spdcoop$wheelOn.invoke(null);
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}

	@Unique
	private static void spdcoop$reflect() {
		if (spdcoop$tried) return;
		spdcoop$tried = true;
		try {
			Class<?> tool = Class.forName("com.shatteredpixel.shatteredpixeldungeon.ui.Toolbar$Tool");
			Class<?> slotTool = Class.forName("com.shatteredpixel.shatteredpixeldungeon.ui.Toolbar$QuickslotTool");
			spdcoop$fieldQuick = field(Toolbar.class, "btnQuick");
			spdcoop$fieldWait = field(Toolbar.class, "btnWait");
			spdcoop$fieldSearch = field(Toolbar.class, "btnSearch");
			spdcoop$fieldInventory = field(Toolbar.class, "btnInventory");
			spdcoop$fieldSwap = field(Toolbar.class, "btnSwap");
			spdcoop$fieldBase = field(tool, "base");
			spdcoop$frame = method(tool, "frame", int.class, int.class, int.class, int.class);
			spdcoop$border = method(slotTool, "border", int.class, int.class);
			spdcoop$enable = method(tool, "enable", boolean.class);
		} catch (ReflectiveOperationException e) {
			spdcoop$frame = null;
		}
	}

	@Unique
	private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
		Field f = owner.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	@Unique
	private static Method method(Class<?> owner, String name, Class<?>... args) throws NoSuchMethodException {
		Method m = owner.getDeclaredMethod(name, args);
		m.setAccessible(true);
		return m;
	}
}