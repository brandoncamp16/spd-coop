package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.ui.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.Rows;
import spdcoop.base.ui.Volume;

/** A slider for everything together beside the two the game has, and one for ambience if a mod brings some. */
@Mixin(targets = "com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings$AudioTab", priority = 900)
abstract class AudioTabMixin extends Component {
	@Shadow RenderedTextBlock title;
	@Shadow ColorBlock sep1, sep2, sep3;
	@Shadow OptionSlider optMusic, optSFX;
	@Shadow CheckBox chkMusicMute, chkMuteSFX, chkIgnoreSilent, chkMusicBG;
	@Unique private OptionSlider spdcoop$master, spdcoop$ambient;

	@Inject(method = "createChildren", at = @At("TAIL"))
	private void spdcoop$names(CallbackInfo ci) {
		add(spdcoop$master = Volume.masterSlider());
		spdcoop$ambient = Volume.ambient.get();
		if (spdcoop$ambient != null) add(spdcoop$ambient);
		Rows.small(spdcoop$master, optMusic, optSFX, spdcoop$ambient);
		if (chkMusicBG != null) chkMusicBG.text(Rows.words(chkMusicBG.text(), "Play Music In Background"));
		sep2.visible = false;
		if (sep3 != null) sep3.visible = false;
	}

	@Inject(method = "layout", at = @At("TAIL"))
	private void spdcoop$rows(CallbackInfo ci) {
		Rows rows = new Rows(width).title(title, sep1);
		if (spdcoop$ambient != null) rows.row(spdcoop$master, optMusic).row(optSFX, spdcoop$ambient);
		else rows.row(spdcoop$master).row(optMusic, optSFX);
		height = rows.row(chkMusicMute, chkMuteSFX).row(chkIgnoreSilent).row(chkMusicBG).bottom();
	}
}
