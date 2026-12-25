package spdcoop.base.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.Game;
import spdcoop.api.tutorial.Tip;
import spdcoop.api.tutorial.TutorialPart;

/** Says something in the log the first time it is useful, and never stops the game for it. */
public final class Tips {
	/** Seconds between two looks, and between two tips. */
	private static final float LOOK = 1, REST = 60;
	private static float look = LOOK, rest = 5;

	private Tips() {}

	/** Called every frame of the dungeon. */
	public static void frame() {
		rest -= Game.elapsed;
		if ((look -= Game.elapsed) > 0) return;
		look = LOOK;
		if (rest > 0 || Practice.on() || !Tutorials.tips() || Dungeon.hero == null || Dungeon.level == null || !Dungeon.hero.isAlive() || GameScene.showingWindow()) return;
		for (TutorialPart p : Tutorials.parts()) for (Tip t : p.tips()) {
			if (Tutorials.seen(t.id()) || !t.when().getAsBoolean()) continue;
			Tutorials.saw(t.id());
			GLog.h("Tip: " + t.text().get().replace("_", "")); // the log has no colours for names
			rest = REST;
			return;
		}
	}
}
