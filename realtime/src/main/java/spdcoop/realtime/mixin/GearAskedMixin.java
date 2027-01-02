package spdcoop.realtime.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.realtime.Gear;

/** The same where the game first asks which weapon of a champion, or which ring, it is for. */
@Mixin(targets = {"com.shatteredpixel.shatteredpixeldungeon.items.KindOfWeapon$1", "com.shatteredpixel.shatteredpixeldungeon.items.KindofMisc$1"})
abstract class GearAskedMixin {
	@Inject(method = "onSelect", at = @At("HEAD"))
	private void spdcoop$begins(int index, CallbackInfo ci) { Gear.begins(); }

	@WrapOperation(method = "onSelect", at = @At(value = "INVOKE", ordinal = 0, target = "Lcom/shatteredpixel/shatteredpixeldungeon/QuickSlot;setSlot(ILcom/shatteredpixel/shatteredpixeldungeon/items/Item;)V"))
	private void spdcoop$swap(QuickSlot all, int slot, Item worn, Operation<Void> rules) { Gear.on(all, slot, worn); }
}
