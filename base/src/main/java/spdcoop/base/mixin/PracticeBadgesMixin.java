package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.tutorial.Practice;

/** Nobody earns a badge in the practice room, nor is told so. */
@Mixin(Badges.class)
abstract class PracticeBadgesMixin {
	@Inject(method = "displayBadge", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$none(Badges.Badge badge, CallbackInfo ci) { if (Practice.on()) ci.cancel(); }
}
