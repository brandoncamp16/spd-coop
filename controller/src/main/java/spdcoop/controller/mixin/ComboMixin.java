package spdcoop.controller.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Combo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.controller.ControllerTutorial;

/** Tells the tutorial that a move of the combo was really made, and not only looked at. */
@Mixin(Combo.class)
abstract class ComboMixin {
	@Inject(method = "doAttack", at = @At("HEAD"))
	private void spdcoop$struck(Char enemy, CallbackInfo ci) { ControllerTutorial.usedAbility = true; }

	@Inject(method = "useMove", at = @At("HEAD"))
	private void spdcoop$parried(Combo.ComboMove move, CallbackInfo ci) { if (move == Combo.ComboMove.PARRY) ControllerTutorial.usedAbility = true; }
}
