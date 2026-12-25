package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.server.headless.Stage;

/** In a public dungeon an opened chest is followed by another. */
@Mixin(Heap.class)
abstract class LootedMixin {
	@Shadow public Heap.Type type;

	@Inject(method = "open", at = @At("HEAD"))
	private void spdcoop$opened(Hero hero, CallbackInfo ci) { if (Stage.looted != null) Stage.looted.accept(type); }
}
