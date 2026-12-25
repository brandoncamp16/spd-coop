package spdcoop.controller.mixin;

import com.watabou.input.InputHandler;
import com.watabou.noosa.ui.Cursor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.controller.MousePointer;

/** Moving the mouse takes over from the controller, and the other way round. In a wheel the mouse has no place, and the game asks it by itself. */
@Mixin(InputHandler.class)
abstract class MouseMovedMixin {
	@Inject(method = "mouseMoved", at = @At("HEAD"), cancellable = true)
	private void spdcoop$moved(int x, int y, CallbackInfoReturnable<Boolean> cir) {
		if (!Cursor.isCursorCaptured() && !MousePointer.moved(x, y)) cir.setReturnValue(true);
	}
}
