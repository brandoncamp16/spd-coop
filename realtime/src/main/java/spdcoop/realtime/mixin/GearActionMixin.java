package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.realtime.Gear;

/** Only what has a default action can be in a quickslot, so weapons, armor and rings get one. */
@Mixin({Item.class, MeleeWeapon.class, MagesStaff.class, RingOfForce.class})
abstract class GearActionMixin {
	@Inject(method = "defaultAction", at = @At("RETURN"), cancellable = true)
	private void spdcoop$gear(CallbackInfoReturnable<String> cir) { cir.setReturnValue(Gear.action((Item) (Object) this, cir.getReturnValue())); }
}
