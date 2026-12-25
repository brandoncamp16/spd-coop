package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.HeroSelectScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every game, new or saved, begins with the full-size inventory closed. Once it is open it stays so from floor to floor. */
@Mixin({TitleScene.class, HeroSelectScene.class})
abstract class InventoryClosedMixin {
	@Inject(method = "create", at = @At("HEAD"))
	private void spdcoop$close(CallbackInfo ci) { InventoryOpenAccess.spdcoop$open(false); }
}
