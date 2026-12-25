package spdcoop.splitscreen.mixin;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.splitscreen.SplitWindow;

/** The size of a part of the screen is not the size that the player's window has the next time. */
@Mixin(SPDSettings.class)
abstract class SplitSizeMixin {
	@Inject(method = {"windowResolution(Lcom/watabou/utils/Point;)V", "windowMaximized(Z)V"}, at = @At("HEAD"), cancellable = true)
	private static void spdcoop$forget(CallbackInfo ci) {
		if (SplitWindow.active()) ci.cancel();
	}
}
