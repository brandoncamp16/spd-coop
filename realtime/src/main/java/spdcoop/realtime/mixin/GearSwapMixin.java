package spdcoop.realtime.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.realtime.Gear;

/** What is taken off for something in a quickslot goes into that slot, see {@link Gear}. */
@Mixin(EquipableItem.class)
abstract class GearSwapMixin {
	@Shadow protected static int slotOfUnequipped;

	@Inject(method = "execute", at = @At("HEAD"))
	private void spdcoop$begins(Hero hero, String action, CallbackInfo ci) { Gear.begins(); }

	@Inject(method = "doUnequip(Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Hero;ZZ)Z", at = @At("RETURN"))
	private void spdcoop$off(Hero hero, boolean collect, boolean single, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && collect) Gear.off((Item) (Object) this, slotOfUnequipped);
	}

	@WrapOperation(method = "execute", at = @At(value = "INVOKE", ordinal = 0, target = "Lcom/shatteredpixel/shatteredpixeldungeon/QuickSlot;setSlot(ILcom/shatteredpixel/shatteredpixeldungeon/items/Item;)V"))
	private void spdcoop$swap(QuickSlot all, int slot, Item worn, Operation<Void> rules) { Gear.on(all, slot, worn); }
}
