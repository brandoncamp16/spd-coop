package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.server.practice.StageLevel;

/** The bots of the tutorial play in a room of their own. */
@Mixin(Dungeon.class)
abstract class PracticeStageMixin {
	@Inject(method = "newLevel", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$stage(CallbackInfoReturnable<Level> cir) {
		if (!StageLevel.only) return;
		Dungeon.level = null;
		Actor.clear();
		Level stage = new StageLevel();
		stage.create();
		cir.setReturnValue(stage);
	}
}
