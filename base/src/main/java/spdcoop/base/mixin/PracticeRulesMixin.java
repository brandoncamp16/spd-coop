package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.base.tutorial.Practice;
import spdcoop.base.tutorial.PracticeLevel;

/** The practice room takes the place of the first floor, without the challenges the player has chosen for their games. */
@Mixin(Dungeon.class)
abstract class PracticeRulesMixin {
	@Inject(method = "newLevel", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$room(CallbackInfoReturnable<Level> cir) {
		if (!Practice.on()) return;
		Dungeon.level = null;
		Actor.clear();
		Level room = new PracticeLevel();
		room.create();
		cir.setReturnValue(room);
	}

	@Inject(method = "isChallenged", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$easy(int mask, CallbackInfoReturnable<Boolean> cir) { if (Practice.on()) cir.setReturnValue(false); }

	/** Nobody is ranked for it either. */
	@Inject(method = "fail", at = @At("HEAD"), cancellable = true)
	private static void spdcoop$noEnd(Object cause, CallbackInfo ci) { if (Practice.on()) ci.cancel(); }
}
