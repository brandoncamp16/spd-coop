package spdcoop.soundtrack.mixin;

import com.watabou.noosa.ui.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.Heading;
import spdcoop.base.ui.Rows;
import spdcoop.soundtrack.Ambience;
import spdcoop.soundtrack.BetterBox;
import spdcoop.soundtrack.Soundtrack.Better;

/** Adds the three switches below the settings Audio tab's own rows. */
@Mixin(targets = "com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings$AudioTab")
abstract class AudioTabMixin extends Component {
	@Unique private Heading spdcoop$heading;
	@Unique private BetterBox spdcoop$sfx, spdcoop$ambience, spdcoop$music;

	@Inject(method = "createChildren", at = @At("TAIL"))
	private void spdcoop$build(CallbackInfo ci) {
		add(spdcoop$heading = new Heading("Enhanced Audio"));
		add(spdcoop$sfx = new BetterBox(Better.SFX));
		add(spdcoop$ambience = new BetterBox(Better.AMBIENCE));
		add(spdcoop$music = new BetterBox(Better.MUSIC));
		Ambience.fade();
	}

	@Inject(method = "layout", at = @At("TAIL"))
	private void spdcoop$place(CallbackInfo ci) {
		height = new Rows(width).space(height + 1).row(spdcoop$heading).row(spdcoop$music, spdcoop$ambience).row(spdcoop$sfx).bottom();
	}
}
