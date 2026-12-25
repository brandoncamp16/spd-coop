package spdcoop.soundtrack.mixin;

import com.watabou.noosa.audio.Sample;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.soundtrack.Soundtrack;

/** Puts better sounds in the place of a few of the game's. */
@Mixin(Sample.class)
abstract class SampleMixin {
	@Shadow private boolean enabled;
	@Shadow private float globalVolume;

	@Inject(method = "play(Ljava/lang/Object;FFF)J", at = @At("HEAD"), cancellable = true)
	private void spdcoop$replace(Object id, float left, float right, float pitch, CallbackInfoReturnable<Long> cir) {
		if (Soundtrack.replaces(id, left, right, pitch, enabled ? globalVolume : 0)) cir.setReturnValue(-1L);
	}
}
