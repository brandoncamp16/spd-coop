package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollingListPane;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndJournal;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndStory;
import com.watabou.noosa.audio.Sample;
import com.watabou.noosa.ui.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.TutorialPart;
import spdcoop.base.tutorial.Tutorials;

/** Every mod's own pages, below those of the game. They can be read from the start and do not lie in the dungeon. */
@Mixin(WndJournal.GuideTab.class)
abstract class GuideTabMixin extends Component {
	@Shadow private ScrollingListPane list;

	@Inject(method = "updateList", at = @At("TAIL"))
	private void spdcoop$pages(CallbackInfo ci) {
		for (TutorialPart part : Tutorials.parts()) {
			if (part.pages().isEmpty()) continue;
			list.addTitle(part.name());
			for (GuidePage p : part.pages()) list.addItem(new ScrollingListPane.ListItem(new ItemSprite(p.picture()), null, p.title()) {
				@Override
				public boolean onClick(float x, float y) {
					if (!inside(x, y)) return false;
					Sample.INSTANCE.play(Assets.Sounds.CLICK);
					ShatteredPixelDungeon.scene().addToFront(new WndStory(new ItemSprite(p.picture()), p.title(), p.text().get()));
					return true;
				}
			});
		}
		list.setRect(x, y, width, height);
	}
}
