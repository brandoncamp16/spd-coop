package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.server.headless.Stage;

/** The game leaves one mask, if whoever struck last has no subclass yet. In a run there is one for every hero, as long as anybody needs one. */
@Mixin(Tengu.class)
abstract class MoreMasksMixin {
	@Inject(method = "die", at = @At("HEAD"))
	private void spdcoop$masks(Object cause, CallbackInfo ci) {
		if (Stage.rewards == null || !Stage.rewards.maskNeeded()) return;
		int own = Dungeon.hero.subClass == HeroSubClass.NONE ? 1 : 0;
		for (int i = Stage.rewards.party() - own; i > 0; i--) Dungeon.level.drop(new TengusMask(), ((Char) (Object) this).pos).sprite.drop();
	}
}
