package spdcoop.splitscreen.mixin;

import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;
import com.watabou.noosa.ui.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.splitscreen.Splitscreen;

/** There is one window for all players on this computer, and the first of them has it, and says how two share it. */
@Mixin(targets = "com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings$DisplayTab")
abstract class SplitDisplayTabMixin extends Component {
	@Shadow CheckBox chkFullscreen;
	@Unique private CheckBox spdcoop$vertical;

	@Inject(method = "createChildren", at = @At("TAIL"))
	private void spdcoop$firstPlayers(CallbackInfo ci) {
		if (Splitscreen.guest()) {
			chkFullscreen.text("Fullscreen: Player 1");
			chkFullscreen.enable(false);
			return;
		}
		spdcoop$vertical = new CheckBox("2 Player Split-Screen Vertical") {
			@Override
			protected void onClick() {
				super.onClick();
				Splitscreen.vertical(checked());
			}
		};
		spdcoop$vertical.checked(Splitscreen.vertical());
		add(spdcoop$vertical);
	}

	@Inject(method = "layout", at = @At("TAIL"))
	private void spdcoop$below(CallbackInfo ci) {
		if (spdcoop$vertical == null) return;
		spdcoop$vertical.setRect(0, y + height + 1, width, 16);
		height = spdcoop$vertical.bottom() - y;
	}
}
