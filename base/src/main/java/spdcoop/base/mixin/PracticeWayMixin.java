package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.watabou.utils.DeviceCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.base.tutorial.Practice;

/** The story of the sewers waits for the first real game. */
@Mixin(InterlevelScene.class)
abstract class PracticeWayMixin {
	@Redirect(method = "create", at = @At(value = "INVOKE", target = "Lcom/watabou/utils/DeviceCompat;isDebug()Z"))
	private boolean spdcoop$noStory() { return Practice.on() || DeviceCompat.isDebug(); }
}
