package spdcoop.server.headless.mixin;

import com.watabou.noosa.audio.Music;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A headless game has nothing to play music on. A boss fight would fill the log with errors over it. */
@Mixin(Music.class)
abstract class MusicMixin {
	@Inject(method = {"play", "playTracks", "fadeOut", "end"}, at = @At("HEAD"), cancellable = true)
	private void spdcoop$silence(CallbackInfo ci) { ci.cancel(); }
}
