package spdcoop.controller.mixin;

import com.watabou.noosa.TextInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.controller.Pads;

/** Developer testing: while keys stand in for a controller, a text box only gets them once it has been clicked. */
@Mixin(TextInput.class)
abstract class TextFocusMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void spdcoop$leaveKeys(CallbackInfo ci) {
		if (Pads.DEVELOPER) ((TextInputAccess) this).spdcoop$field().getStage().setKeyboardFocus(null);
	}
}
