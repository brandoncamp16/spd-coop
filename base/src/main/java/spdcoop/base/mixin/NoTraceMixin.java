package spdcoop.base.mixin;

import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.base.tutorial.Practice;

/** Saved games, badges, rankings and the journal are all written here. Nothing is while the practice room is open, except for the keys. */
@Mixin(FileUtils.class)
abstract class NoTraceMixin {
	@Unique private static final String KEYS = "keybinds.dat";

	@Inject(method = "bundleToFile", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$write(String name, Bundle bundle, CallbackInfo ci) { if (Practice.on() && !name.equals(KEYS)) ci.cancel(); }

	@Inject(method = "overwriteFile", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$overwrite(String name, int bytes, CallbackInfo ci) { if (Practice.on()) ci.cancel(); }

	@Inject(method = {"deleteFile", "deleteDir"}, at = @At("HEAD"), cancellable = true)
	private static void spdcoop$delete(String name, CallbackInfoReturnable<Boolean> cir) { if (Practice.on()) cir.setReturnValue(false); }
}
