package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.server.headless.Stage;

/**
 * What lands on the floor sets off a trap, holds a door open or falls into a well. The game does that only while the
 * dungeon is on its screen, so here it is done whenever a floor is being played.
 */
@Mixin(Level.class)
abstract class LandedMixin {
	@Shadow public abstract void pressCell(int cell);

	@Inject(method = "drop", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/ShatteredPixelDungeon;scene()Lcom/watabou/noosa/Scene;"))
	private void spdcoop$landed(Item item, int cell, CallbackInfoReturnable<Heap> cir) {
		if (Stage.sink != null && Dungeon.level == (Object) this) pressCell(cell);
	}
}
