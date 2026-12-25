package spdcoop.soundtrack.mixin;

import com.watabou.noosa.audio.Music;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.soundtrack.Soundtrack;

/** Keeps the original player silent while better music is on, and drives ours. */
@Mixin(Music.class)
abstract class MusicMixin {
	@Shadow private float volume;
	@Shadow private boolean paused;
	@Shadow String[] trackList;

	@ModifyVariable(method = "enable", at = @At("HEAD"), argsOnly = true)
	private boolean spdcoop$enable(boolean on) { return Soundtrack.gameMusic(on); }

	@Inject(method = "update", at = @At("HEAD"))
	private void spdcoop$update(CallbackInfo ci) { Soundtrack.update(volume, paused, trackList != null); }
}
