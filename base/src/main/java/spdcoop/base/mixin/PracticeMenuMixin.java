package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndGame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.tutorial.Practice;

/** In the practice room the pause menu can also skip a lesson, for whoever has no mouse in hand. */
@Mixin(WndGame.class)
abstract class PracticeMenuMixin extends Window {
	@Shadow private int pos;
	@Shadow private void addButton(RedButton button) {}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void spdcoop$skip(CallbackInfo ci) {
		if (!Practice.on()) return;
		addButton(new RedButton("Skip This Lesson") {
			@Override protected void onClick() {
				hide();
				Practice.skip();
			}
		});
		resize(width, pos);
	}
}
