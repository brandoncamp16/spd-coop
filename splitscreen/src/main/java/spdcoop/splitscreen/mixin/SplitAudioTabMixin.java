package spdcoop.splitscreen.mixin;

import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.ui.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.splitscreen.Splitscreen;

/** The first player's window plays everything, at that player's volume. */
@Mixin(targets = "com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings$AudioTab")
abstract class SplitAudioTabMixin extends Component {
	@Shadow RenderedTextBlock title;

	@Inject(method = "layout", at = @At("HEAD"))
	private void spdcoop$firstPlayers(CallbackInfo ci) {
		if (!Splitscreen.guest() || title == null) return;
		title.text("Audio: Player 1 Sets It");
		for (Gizmo g : members) {
			if (g instanceof OptionSlider s) s.enable(false);
			if (g instanceof CheckBox c) c.enable(false);
		}
	}
}
