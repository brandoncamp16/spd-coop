package spdcoop.controller.mixin;

import com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput;
import com.watabou.noosa.TextInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.api.Typing;

/** The game's own window for a text brings up the controller's keyboard. */
@Mixin(WndTextInput.class)
abstract class AskToTypeMixin {
	@Shadow protected TextInput textBox;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void spdcoop$keyboard(CallbackInfo ci) { Typing.ask.accept(textBox); }
}
