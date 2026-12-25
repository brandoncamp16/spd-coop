package spdcoop.client.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.input.PointerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.client.NetGame;

/** A held key or stick asks for one step at a time. A click or the cursor can strike a friend, which walking into them never does. */
@Mixin(CellSelector.class)
abstract class CellSelectorMixin {
	@Shadow public CellSelector.Listener listener;

	@Inject(method = "select", at = @At("HEAD"), cancellable = true)
	private void spdcoop$strike(int cell, int button, CallbackInfo ci) {
		if (cell >= 0 && button != PointerEvent.RIGHT && listener != null && listener.prompt() == null && !GameScene.interfaceBlockingHero() && NetGame.strike(cell)) ci.cancel();
	}

	@Inject(method = "processKeyHold", at = @At("HEAD"), cancellable = true)
	private void spdcoop$oneStep(CallbackInfo ci) {
		if (NetGame.stepping()) ci.cancel();
	}
}
