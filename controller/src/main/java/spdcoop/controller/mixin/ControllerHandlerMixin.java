package spdcoop.controller.mixin;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.watabou.input.ControllerHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.controller.MousePointer;
import spdcoop.controller.Pads;

/**
 * With SDL running, the game's own controller library is never started. Without it, what that library
 * reports goes through the same button map.
 */
@Mixin(ControllerHandler.class)
abstract class ControllerHandlerMixin {
	@Inject(method = "controllersSupported", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$supported(CallbackInfoReturnable<Boolean> cir) {
		if (Pads.start()) cir.setReturnValue(true);
	}

	@Inject(method = "isControllerConnected", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$connected(CallbackInfoReturnable<Boolean> cir) {
		if (Pads.start()) cir.setReturnValue(Pads.device() != null);
	}

	@Inject(method = "vibrationSupported", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$canVibrate(CallbackInfoReturnable<Boolean> cir) {
		if (Pads.start()) cir.setReturnValue(Pads.device() != null);
	}

	@Inject(method = "vibrate", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$vibrate(int millis, CallbackInfo ci) {
		if (!Pads.start()) return;
		Pads.rumble(millis);
		ci.cancel();
	}

	@Inject(method = "setControllerPointer", at = @At(value = "INVOKE", target = "Lcom/badlogic/gdx/Input;setCursorCatched(Z)V", shift = At.Shift.AFTER))
	private static void spdcoop$swapped(boolean active, CallbackInfo ci) { MousePointer.swapped(); }

	@Inject(method = "buttonDown", at = @At("HEAD"), cancellable = true)
	private void spdcoop$down(Controller controller, int buttonCode, CallbackInfoReturnable<Boolean> cir) { spdcoop$button(controller, buttonCode, 1, cir); }

	@Inject(method = "buttonUp", at = @At("HEAD"), cancellable = true)
	private void spdcoop$up(Controller controller, int buttonCode, CallbackInfoReturnable<Boolean> cir) { spdcoop$button(controller, buttonCode, 0, cir); }

	@org.spongepowered.asm.mixin.Unique
	private static void spdcoop$button(Controller controller, int buttonCode, float value, CallbackInfoReturnable<Boolean> cir) {
		int key = ControllerHandler.buttonToKey(controller, buttonCode);
		String input = key == Input.Keys.UNKNOWN ? null : Pads.inputFor(key);
		if (input != null) Pads.give(input, value);
		cir.setReturnValue(input != null);
	}

	@Inject(method = "axisMoved", at = @At("HEAD"), cancellable = true)
	private void spdcoop$axis(Controller controller, int axisCode, float value, CallbackInfoReturnable<Boolean> cir) {
		ControllerMapping m = controller.getMapping();
		int axis = axisCode == m.axisLeftX ? 0 : axisCode == m.axisLeftY ? 1 : axisCode == m.axisRightX ? 2 : axisCode == m.axisRightY ? 3 : axisCode;
		if (axis <= 5) Pads.giveAxis(axis, value); // 4 and 5 are the triggers
		cir.setReturnValue(true);
	}
}
