package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import spdcoop.server.BossHealth;

/** Where a boss is to last longer against a party, each blow takes less off it. */
@Mixin(Char.class)
abstract class ToughBossMixin {
	@ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int spdcoop$share(int damage, int same, Object by) { return BossHealth.damage((Char) (Object) this, damage, by); }
}
