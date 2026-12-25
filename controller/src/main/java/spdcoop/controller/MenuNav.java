package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.scenes.AlchemyScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.HeroSelectScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ExitButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.input.ControllerHandler;
import com.watabou.input.KeyEvent;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.utils.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import spdcoop.controller.mixin.GroupAccess;
import spdcoop.controller.mixin.HeroSelectAccess;

/**
 * Highlight movement on every screen but the dungeon: the direction pad moves a frame
 * between the scene's buttons and A presses the framed one. Windows take priority: while one is
 * open over a menu scene, {@link WindowNav} has the pad and the scene stays quiet.
 */
public final class MenuNav implements Signal.Listener<KeyEvent> {
	private static MenuNav instance;

	private Focus focus;
	/** Nothing is framed on a menu screen until the player goes somewhere. */
	private boolean framed;
	private boolean used;

	/** Registers the one listener, unless it is there. Called every frame: the game forgets all of them whenever a dungeon has loaded. */
	public static void attach() {
		if (instance == null) instance = new MenuNav();
		KeyEvent.addKeyListener(instance);
	}

	@Override
	public boolean onSignal(KeyEvent e) {
		if (!ControllerHandler.controllerActive) return false;
		Group s = Game.scene();
		if (s == null || s instanceof GameScene) return false; // the dungeon has its own controls
		if (hasWindow(s)) {
			hideFrame();
			return false;
		}
		int dx = e.code == WindowNav.RIGHT ? 1 : e.code == WindowNav.LEFT ? -1 : 0;
		int dy = e.code == WindowNav.DOWN ? 1 : e.code == WindowNav.UP ? -1 : 0;
		boolean press = e.code == WindowNav.PRESS;
		if (dx == 0 && dy == 0 && !press) return false;
		if (!e.pressed) return true; // the press already did the work
		used = true;
		if (focus == null || focus.root() != s) {
			focus = focus(s);
			framed = false;
		}
		if (press) {
			if (framed) focus.press();
			else focus.refresh(-1); // show where the frame is
			if (hasWindow(s)) focus.hide(); // the press opened a window: the frame must not peek over it
		} else {
			focus.move(dx, dy);
		}
		framed = true;
		return true;
	}

	/** Another screen has opened. {@code frame}: the player sees at once where they are, and not only once they go somewhere. */
	static void arrived(boolean frame) {
		attach();
		if (!frame || !ControllerHandler.controllerActive || Game.scene() instanceof InterlevelScene) return;
		PadCursor.hide(); // left over from the dungeon
		instance.focus = focus(Game.scene());
		instance.framed = true;
	}

	private static Focus focus(Group s) {
		if (s instanceof AlchemyScene) return new Focus(s, all -> all, MenuNav::ingredients, (all, from) -> all, true);
		return new Focus(s, s instanceof TitleScene ? MenuNav::wide : s instanceof HeroSelectScene ? MenuNav::heroSelect : all -> all, MenuNav::first);
	}

	/** Marks what the mouse is on. A controller goes on from there. */
	private static void hover(Group s) {
		if (hasWindow(s)) {
			hideFrame();
			return;
		}
		if (instance.focus == null || instance.focus.root() != s) {
			instance.focus = focus(s);
			instance.framed = false;
		}
		instance.framed |= instance.focus.hover();
	}

	/** Keeps the frame on its button while the screen changes, or under the mouse. Called every frame. */
	static void refresh() {
		if (instance == null) return;
		Group s = Game.scene();
		if (!ControllerHandler.controllerActive) {
			hover(s);
			return;
		}
		// The alchemy table is played like the inventory: the player sees at once where they are.
		if (s instanceof AlchemyScene && ControllerHandler.controllerActive && (instance.focus == null || instance.focus.root() != s)) {
			instance.focus = focus(s);
			instance.framed = true;
		}
		if (instance.focus == null || !instance.framed) return;
		if (instance.focus.root() == s && !hasWindow(s) && !PadCursor.shown()) instance.focus.refresh(-1);
	}

	/** Whether the controller was used on a menu screen since this was last asked. */
	public static boolean takeUsed() {
		boolean was = instance != null && instance.used;
		if (was) instance.used = false;
		return was;
	}

	/** Lets go of a slider. False if none was held. */
	static boolean letGo() { return instance != null && instance.focus != null && instance.focus.letGo(); }

	/**
	 * The title's buttons without the icon-only ones (exit, scroll chevron): a frame around an icon
	 * there reads as noise. Back leaves the game too.
	 */
	private static List<Spot> wide(List<Spot> all) { return some(all, s -> s.item().width() >= 40); }

	/** Without the arrow that hides everything there is to press. It sits in the way of Start. */
	private static List<Spot> heroSelect(List<Spot> all) {
		Object arrow = ((HeroSelectAccess) Game.scene()).spdcoop$hides();
		return some(all, s -> s.item() != arrow);
	}

	/** What goes into the pot, before the pages of the guide beside it. */
	private static List<Spot> ingredients(List<Spot> all) { return some(all, s -> s.item().getClass().getName().contains("$InputButton")); }

	/** The heroes, where there are some to choose from; the button that leaves the screen never comes first. */
	private static List<Spot> first(List<Spot> all) {
		List<Spot> heroes = some(all, s -> s.item().getClass().getName().endsWith("$HeroBtn"));
		return heroes.size() < all.size() ? heroes : some(all, s -> !(s.item() instanceof ExitButton));
	}

	/** Those that fit, or all of them if none does. */
	private static List<Spot> some(List<Spot> all, Predicate<Spot> fits) {
		List<Spot> out = new ArrayList<>();
		for (Spot s : all) if (fits.test(s)) out.add(s);
		return out.isEmpty() ? all : out;
	}

	/** Hides the menu frame; {@link WindowNav} calls this so a leftover frame never peeks out over an open window. */
	static void hideFrame() {
		if (instance != null && instance.focus != null) instance.focus.hide();
	}

	/** True while a window sits over the scene, so WindowNav gets the pad first. */
	private static boolean hasWindow(Group g) {
		return hasWindow(g, 0);
	}

	private static boolean hasWindow(Group g, int depth) {
		if (depth > 2) return false;
		ArrayList<Gizmo> members = ((GroupAccess) g).spdcoop$members();
		if (members == null) return false;
		for (int i = 0; i < members.size(); i++) {
			Gizmo m = members.get(i);
			if (m instanceof Window) return true;
			if (m instanceof Group child && hasWindow(child, depth + 1)) return true;
		}
		return false;
	}
}
