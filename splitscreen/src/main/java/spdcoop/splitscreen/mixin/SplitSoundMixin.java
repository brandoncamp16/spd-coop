package spdcoop.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.watabou.noosa.audio.Sample;
import org.spongepowered.asm.mixin.Mixin;
import spdcoop.splitscreen.Guest;
import spdcoop.splitscreen.Splitscreen;

/** With several players on one computer the first one's window plays every sound, and each only once. */
@Mixin(Sample.class)
abstract class SplitSoundMixin {
	@WrapMethod(method = "play(Ljava/lang/Object;FFF)J")
	private long spdcoop$once(Object id, float left, float right, float pitch, Operation<Long> play) {
		if (Splitscreen.guest()) {
			Guest.sound(id, left, right, pitch);
			return -1;
		}
		return Splitscreen.hears(id) ? play.call(id, left, right, pitch) : -1;
	}
}
