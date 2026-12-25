package spdcoop.controller.mixin;

import com.watabou.noosa.Game;
import com.shatteredpixel.shatteredpixeldungeon.ui.ExitButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.controller.Quit;

/** The button in the corner of the title, which Back also presses. */
@Mixin(ExitButton.class)
abstract class QuitButtonMixin {
	@Redirect(method = "onClick", at = @At(value = "INVOKE", target = "Lcom/watabou/noosa/Game;finish()V"))
	private void spdcoop$ask(Game game) { if (!Quit.asks()) game.finish(); }
}
