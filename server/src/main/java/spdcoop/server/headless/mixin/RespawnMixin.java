package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.server.Respawns;

/** Enemies come back sooner for a party, and never before the eyes of one of them. */
@Mixin(Level.class)
abstract class RespawnMixin {
	@Inject(method = "respawnCooldown", at = @At("RETURN"), cancellable = true)
	private void spdcoop$sooner(CallbackInfoReturnable<Float> ci) { ci.setReturnValue(Respawns.cooldown(ci.getReturnValueF())); }

	@Redirect(method = "spawnMob", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/levels/Level;randomRespawnCell(Lcom/shatteredpixel/shatteredpixeldungeon/actors/Char;)I"))
	private int spdcoop$unseen(Level level, Char who) {
		int cell = level.randomRespawnCell(who);
		return Respawns.seen(cell) ? -1 : cell;
	}
}
