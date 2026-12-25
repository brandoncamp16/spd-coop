package spdcoop.soundtrack;

import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import java.util.List;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.TutorialPart;

/** This mod's page in the guidebook. */
public final class SoundtrackTutorial implements TutorialPart {
	@Override public String name() { return "Enhanced Audio"; }
	@Override public String news() { return "Other sounds, ambience and music."; }
	@Override public int order() { return 70; }

	@Override
	public List<GuidePage> pages() {
		return List.of(new GuidePage("Enhanced Audio", ItemSpriteSheet.ARTIFACT_HORN1, () -> "Recorded by a player, and switched on in the _Audio Settings_, each by itself: _Better SFX_ for hits, steps, doors and items, _Better Ambience_ for the quiet and the dripping water of the dungeon, and _Better Music_. The ambience has a volume of its own. The original is still there when you switch them off."));
	}
}
