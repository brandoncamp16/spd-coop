package spdcoop.shopkeeper;

import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import java.util.List;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.TutorialPart;

/** This mod's page in the guidebook. */
public final class ShopkeeperTutorial implements TutorialPart {
	@Override public String name() { return "Killable Shopkeeper"; }
	@Override public String news() { return "Shopkeepers can be fought."; }
	@Override public int order() { return 60; }

	@Override
	public List<GuidePage> pages() {
		return List.of(new GuidePage("Angry Shopkeepers", ItemSpriteSheet.GOLD, () -> "Shopkeepers throw monsters out of their shop. You can also fight them: choose _Attack_ in the shopkeeper's menu.\n\nHe is as strong as the toughest creatures of the region, all at once, and uses their magic. If you win, everything in the shop is yours. There is no taking it back."));
	}
}
