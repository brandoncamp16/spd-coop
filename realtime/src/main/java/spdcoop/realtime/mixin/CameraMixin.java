package spdcoop.realtime.mixin;

import com.watabou.noosa.Camera;
import com.watabou.utils.PointF;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.realtime.TargetView;

/** Only the player moves the view this way: by dragging it, or with the cursor at the edge of the screen. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Inject(method = "shift", at = @At("HEAD"))
	private void spdcoop$dragged(PointF by, CallbackInfo ci) { if ((Object) this == Camera.main) TargetView.dragged(); }
}
