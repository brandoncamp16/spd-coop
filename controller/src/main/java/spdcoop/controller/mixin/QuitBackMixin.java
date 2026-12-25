package spdcoop.controller.mixin;

import com.watabou.noosa.Game;
import com.watabou.noosa.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.controller.Quit;

/** Back on a screen with nowhere to go back to. */
@Mixin(Scene.class)
abstract class QuitBackMixin {
	@Redirect(method = "onBackPressed", at = @At(value = "INVOKE", target = "Lcom/watabou/noosa/Game;finish()V"))
	private void spdcoop$ask(Game game) { if (!Quit.asks()) game.finish(); }
}
