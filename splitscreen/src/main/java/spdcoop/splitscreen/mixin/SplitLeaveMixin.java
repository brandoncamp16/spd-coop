package spdcoop.splitscreen.mixin;

import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndGame;
import com.watabou.noosa.Gizmo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.splitscreen.Splitscreen;

/** Players 2 to 4 have no main menu to go to: their part of the window closes. */
@Mixin(WndGame.class)
abstract class SplitLeaveMixin extends Window {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void spdcoop$name(CallbackInfo ci) {
		if (!Splitscreen.guest()) return;
		String menu = Messages.get(WndGame.class, "menu");
		for (Gizmo g : members) if (g instanceof RedButton b && menu.equals(b.text())) b.text("Exit Game");
	}
}
