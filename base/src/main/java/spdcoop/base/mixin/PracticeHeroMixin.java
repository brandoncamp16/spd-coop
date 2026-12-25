package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.tutorial.Practice;

/** Nobody dies in the practice room. */
@Mixin(Hero.class)
abstract class PracticeHeroMixin {
	@Inject(method = "die", at = @At("HEAD"), cancellable = true)
	private void spdcoop$up(Object cause, CallbackInfo ci) {
		if (!Practice.on()) return;
		Hero h = (Hero) (Object) this;
		h.HP = h.HT;
		ci.cancel();
	}
}
