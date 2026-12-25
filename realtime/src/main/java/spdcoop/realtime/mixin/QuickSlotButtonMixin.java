package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.watabou.input.ControllerHandler;
import com.watabou.input.GameAction;
import com.watabou.input.KeyBindings;
import com.watabou.noosa.BitmapText;
import java.util.List;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.realtime.logic.KeyLabel;

/** Shows a quickslot's key in its lower left corner, the one that items leave free. */
@Mixin(QuickSlotButton.class)
abstract class QuickSlotButtonMixin extends Button {
	@Unique private static final int GOLD = 0xFFDD66;

	@Unique private BitmapText spdcoop$key;
	/** What the name was made from. */
	@Unique private Map<Integer, GameAction> spdcoop$keys;
	@Unique private GameAction spdcoop$action;
	@Unique private int spdcoop$left;
	@Unique private int spdcoop$bottom;

	@Inject(method = "createChildren", at = @At("TAIL"))
	private void spdcoop$label(CallbackInfo ci) {
		spdcoop$key = new BitmapText(PixelScene.pixelFont);
		spdcoop$key.hardlight(GOLD);
		add(spdcoop$key);
	}

	@Inject(method = "slotMargins", at = @At("TAIL"))
	private void spdcoop$margins(int left, int top, int right, int bottom, CallbackInfo ci) {
		spdcoop$left = left;
		spdcoop$bottom = bottom;
		spdcoop$place();
	}

	@Inject(method = "layout", at = @At("TAIL"))
	private void spdcoop$laidOut(CallbackInfo ci) { spdcoop$place(); }

	@Unique
	private void spdcoop$place() {
		if (spdcoop$key == null) return;
		spdcoop$key.x = x + spdcoop$left;
		spdcoop$key.y = y + height - spdcoop$key.baseLine() - 1 - spdcoop$bottom;
		PixelScene.align(spdcoop$key);
	}

	/** The player can change the key at any time. With a controller in hand it is of no use. */
	@Inject(method = "update", at = @At("TAIL"))
	private void spdcoop$name(CallbackInfo ci) {
		GameAction action = ControllerHandler.controllerActive ? null : keyAction();
		Map<Integer, GameAction> all = KeyBindingsAccess.spdcoop$keys();
		if (all == spdcoop$keys && action == spdcoop$action) return; // going through all the keys is slow
		spdcoop$keys = all;
		spdcoop$action = action;
		List<Integer> keys = action == null ? List.of() : KeyBindings.getKeyboardKeysForAction(action);
		String name = keys.isEmpty() ? "" : KeyLabel.of(KeyBindings.getKeyName(keys.get(0)));
		if (name.equals(spdcoop$key.text())) return;
		spdcoop$key.text(name);
		spdcoop$key.measure();
		spdcoop$place();
	}

	@Inject(method = "alpha", at = @At("TAIL"))
	private void spdcoop$fade(float value, CallbackInfo ci) { spdcoop$key.alpha(value); }
}
