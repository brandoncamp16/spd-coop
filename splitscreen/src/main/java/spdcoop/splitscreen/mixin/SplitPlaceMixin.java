package spdcoop.splitscreen.mixin;

import com.shatteredpixel.shatteredpixeldungeon.desktop.DesktopPlatformSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.splitscreen.SplitWindow;

/** A window that is one part of the screen stays there. */
@Mixin(DesktopPlatformSupport.class)
abstract class SplitPlaceMixin {
	@Inject(method = "updateSystemUI", at = @At("HEAD"), cancellable = true)
	private void spdcoop$stay(CallbackInfo ci) {
		if (!SplitWindow.active()) return;
		SplitWindow.apply();
		ci.cancel();
	}
}
