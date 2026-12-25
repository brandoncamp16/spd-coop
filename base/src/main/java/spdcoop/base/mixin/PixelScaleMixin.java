package spdcoop.base.mixin;

import com.watabou.utils.DeviceCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A minimised window has no pixels. The game would then make its texts in size 0, which cannot be drawn and stay
 * empty when the window is back. The size from before counts instead.
 */
@Mixin(DeviceCompat.class)
abstract class PixelScaleMixin {
	@Unique private static float spdcoop$x = 1, spdcoop$y = 1;

	@Inject(method = "getRealPixelScaleX", at = @At("RETURN"), cancellable = true)
	private static void spdcoop$x(CallbackInfoReturnable<Float> cir) {
		if (spdcoop$real(cir.getReturnValueF())) spdcoop$x = cir.getReturnValueF();
		else cir.setReturnValue(spdcoop$x);
	}

	@Inject(method = "getRealPixelScaleY", at = @At("RETURN"), cancellable = true)
	private static void spdcoop$y(CallbackInfoReturnable<Float> cir) {
		if (spdcoop$real(cir.getReturnValueF())) spdcoop$y = cir.getReturnValueF();
		else cir.setReturnValue(spdcoop$y);
	}

	@Unique private static boolean spdcoop$real(float scale) { return scale > 0 && scale < Float.POSITIVE_INFINITY; }
}
