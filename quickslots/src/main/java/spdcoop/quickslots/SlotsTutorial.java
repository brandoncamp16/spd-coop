package spdcoop.quickslots;

import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import java.util.List;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.TutorialPart;

/** This mod's page in the guidebook. */
public final class SlotsTutorial implements TutorialPart {
	@Override public String name() { return "Expanded Quick Slots"; }
	@Override public String news() { return "Up to six more quickslots."; }
	@Override public int order() { return 40; }

	@Override
	public List<GuidePage> pages() {
		return List.of(new GuidePage("More Quickslots", ItemSpriteSheet.HOLSTER, () -> "_Extra Quick Slots_ in the _Interface Settings_ sets how many more there are, up to six, and whether they go in one long row or a second one. They have the keys _7_, _8_, _9_, _0_, _-_ and _=_, and can be given others in the key bindings. Zooming is on _[_ and _]_."));
	}
}
