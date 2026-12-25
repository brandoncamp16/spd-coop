package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.watabou.noosa.Game;
import java.util.List;
import spdcoop.api.Controls;

/**
 * New Game and Menu, which the game shows over the dungeon when a run has ended. With modern controls the first of
 * them is marked by itself, with classic ones as soon as the player goes up or down.
 */
final class GameOver {
	/** Seconds before a press counts, while the buttons fade in: until then it was meant for the fight. */
	private static final float LOOK = 1;

	private Focus focus;
	private float shown;
	private boolean marked;

	/** Whether the buttons are there. Called every frame. {@code free}: no window, inventory or cursor is in use instead. */
	boolean frame(GameScene scene, boolean free) {
		if (scene == null || buttons(Spot.in(scene)).isEmpty()) {
			if (focus != null) focus.hide();
			focus = null;
			return false;
		}
		if (focus == null || focus.root() != scene) {
			focus = new Focus(scene, GameOver::buttons, all -> all);
			shown = 0;
			marked = Controls.modern;
		}
		shown += Game.elapsed;
		if (free && marked && shown >= LOOK) focus.refresh(-1);
		else focus.hide();
		return true;
	}

	/** Just now, and not yet to be pressed. */
	boolean fresh() { return shown < LOOK; }
	boolean marked() { return marked; }

	void move(int dy) {
		if (marked) focus.move(0, dy);
		else focus.refresh(-1); // show where the frame is
		marked = true;
	}

	void press() { focus.press(); }

	/** The game has no name for them, but they are the only ones the scene makes itself. */
	private static List<Spot> buttons(List<Spot> all) {
		return all.stream().filter(s -> s.item() instanceof StyledButton && s.item().getClass().getName().startsWith(GameScene.class.getName() + "$")).toList();
	}
}
