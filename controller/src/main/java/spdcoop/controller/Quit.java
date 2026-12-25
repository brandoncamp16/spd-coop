package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Game;

/** Back is pressed in a hurry on a controller, so it asks before it closes the whole game. */
public final class Quit {
	private Quit() {}

	/** True if the player is asked now. False if the game may close, as it does with mouse and keyboard. */
	public static boolean asks() {
		if (!ControllerHandler.controllerActive || Game.scene() == null) return false;
		MenuNav.hideFrame();
		Game.scene().addToFront(new WndOptions("Quit The Game?", "Are you sure you want to quit?", "Quit", "Stay") {
			@Override protected void onSelect(int index) { if (index == 0) Game.instance.finish(); }
		});
		return true;
	}
}
