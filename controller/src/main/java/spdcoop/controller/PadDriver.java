package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.scenes.AlchemyScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventorySlot;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RadialMenu;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndGame;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndHero;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTabbed;
import com.watabou.input.ControllerHandler;
import com.watabou.input.GameAction;
import com.watabou.input.KeyBindings;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Scene;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.PointF;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import spdcoop.api.AttackMode;
import spdcoop.api.ClassItem;
import spdcoop.api.Controls;
import spdcoop.api.HeroControl;
import spdcoop.api.HeroControls;
import spdcoop.base.tutorial.Practice;
import spdcoop.api.LockOn;
import spdcoop.api.Talk;
import spdcoop.base.Refill;
import spdcoop.controller.logic.HighlightNav;
import spdcoop.controller.logic.PadAction;
import spdcoop.controller.logic.PadReader;
import spdcoop.controller.logic.PadTips;
import spdcoop.controller.logic.SlotWalk;
import spdcoop.controller.logic.StickFilter;
import spdcoop.controller.logic.StickMath;
import spdcoop.controller.logic.TapHold;
import spdcoop.controller.mixin.ButtonAccess;
import spdcoop.controller.mixin.GameSceneAccess;
import spdcoop.controller.mixin.GameToolbarAccess;
import spdcoop.controller.mixin.GroupAccess;
import spdcoop.controller.mixin.InventoryPaneAccess;
import spdcoop.controller.mixin.WheelAccess;
import spdcoop.controller.mixin.WndBagAccess;
import spdcoop.controller.mixin.WndTabbedAccess;

/**
 * What the controller's actions do, by what is on the screen.
 *
 * <p>In a window or menu, moving goes from button to button and Select presses the one in the frame. In
 * the dungeon Select presses whatever the cursor is on. The quickslot buttons mark a slot;
 * Select then uses it. An item that needs aiming can be aimed with the cursor or by going from enemy to
 * enemy, and a second Select on its slot fires at the enemy by itself. Throwing weapons go on flying at the
 * same target for as long as Select is pressed in quick succession.
 */
final class PadDriver {
	/** Runs when Select, or another button that can be held, comes up again. */
	private Runnable selectUp;
	private boolean clicking;
	private final List<PadAction> sent = new ArrayList<>();

	/** What the cursor was on along the bottom before it went elsewhere. */
	private ToolRow.Tool lastTool, toolBefore;
	private boolean inWindow;
	private PointF paneBefore;
	/** The full-size inventory at the bottom has the controller. */
	private boolean inPane;
	/** Where the cursor was in each part of the inventory. */
	private final Map<Part, Button> places = new EnumMap<>(Part.class);
	/** An item that waits for the player to pick one of the full quickslots, and where it was picked. */
	private Item putting;
	private Button puttingFrom;
	/** Where to go back to in the inventory after looking at something, or null. */
	private PointF paneAfter;
	private Scene scene;
	/** What the mouse is on over the dungeon. */
	private Focus over;
	private final GameOver gameOver = new GameOver();
	/** Its buttons are on the screen. */
	private boolean ended;

	/** L1 or R1 has marked what the cursor is on. The cursor itself does not show then. */
	private boolean onRow;
	/** The marked slot whose item is being aimed, to go back to afterwards. */
	private ToolRow.Tool aimedFrom;
	private boolean aimed;
	/** How much longer a used item may take until it asks where to, in seconds, and whether it is to be fired as soon as it does. */
	private float aimFor;
	private boolean fireSoon;

	/** Longest time between two presses that belong together, and how long one is ignored after a slot was marked by itself, in seconds. */
	private static final float SPAM = 1, SETTLE = 0.5f;
	private float sincePress = SPAM, settle, settleFor = SETTLE;
	/** The quickslot whose item was used last, or -1. */
	private int usedSlot = -1;
	/** Where the last throw went: at an enemy, or else at a cell. */
	private Char shotAt, firingAt;
	private int shotCell = -1;
	/** Nothing but quick presses since that throw, and whether the one under way goes to the same place. */
	private boolean burst, again;

	/** The button that opened the wheel, while it is still down. */
	private PadAction wheelBy;
	/** The stick was used on the wheel, and does nothing else until it is let go. */
	private boolean stickSpent;
	/** Inventory opens the inventory or the wheel, Heal heals or opens its own, and Ranged takes the item in hand or opens a third. */
	private final TapHold inventory = new TapHold(), heal = new TapHold(), ranged = new TapHold();
	/** The hero's window or the journal, and the pause menu or the attack mode. */
	private final TapHold hero = new TapHold(), pause = new TapHold(), talk = new TapHold();
	/** Where the left stick pointed last, and how long ago in seconds. */
	private float wayX, wayY, sinceWay = WAY;
	/** Modern controls: how long the cursor's stick has been pushed without a cursor, and how long the cursor has been left alone, in seconds. */
	private float pushed, idle;
	/** How long it has to be pushed, so that a knock does nothing, and when the cursor goes away again. */
	private static final float MEANT = 0.1f, LEFT_ALONE = 2;
	/** The dungeon on the screen is the practice room. */
	private boolean practised;
	/** The left stick was still held from walking when aiming began, and does nothing until it is let go. */
	private boolean walkedIn;
	/** The cursor has been moved since aiming began. Before that it may be on the hero, who is no target. */
	private boolean pointed;
	/** How much longer the hero may take to finish what they do before a search is forgotten, in seconds. */
	private float searchFor;
	private static final float WAY = 1, SEARCH_WAITS = 1, AIM_WAITS = 2;

	/** The cursor goes through the open inventory. */
	boolean inPane() { return inPane; }

	/** Lets go of everything. */
	void rest() {
		ControllerHandler.leftStickPosition.set(0, 0);
		ControllerHandler.rightStickPosition.set(0, 0);
	}

	void frame(PadReader pad) {
		Scene s = Game.scene();
		if (s == null) return;
		if (s != scene) { // whatever was held belongs to the scene that is gone
			scene = s;
			selectUp = null;
			clicking = false;
			sent.clear();
			inPane = inWindow = ended = false;
			toolBefore = lastTool = null;
			wheelBy = null;
			putting = null;
			paneAfter = null;
			places.clear();
			for (TapHold b : new TapHold[] {inventory, heal, ranged, hero, pause, talk}) b.forget();
			sinceWay = WAY;
			searchFor = aimFor = 0;
			onRow = aimed = fireSoon = burst = again = false;
			aimedFrom = null;
			usedSlot = shotCell = -1;
			shotAt = null;
			settle = 0;
			if (!(s instanceof GameScene)) MenuNav.arrived(Controls.modern || practised);
			practised = false;
			pushed = idle = 0;
			if (s instanceof AlchemyScene) PadCursor.hide(); // left over from the dungeon; the frame takes its place
		}
		sincePress += Game.elapsed;
		settle -= Game.elapsed;
		sinceWay += Game.elapsed;
		releaseHeld(pad);
		if (KeyBindings.bindingKey) { // the game is waiting for a key of its own
			rest();
			keyQuestion(pad, topWindow(s));
			return;
		}
		if (stickSpent && Math.abs(pad.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT)) < 0.3f && Math.abs(pad.axis(PadAction.MOVE_UP, PadAction.MOVE_DOWN)) < 0.3f
				&& Math.abs(pad.axis(PadAction.CURSOR_LEFT, PadAction.CURSOR_RIGHT)) < 0.3f && Math.abs(pad.axis(PadAction.CURSOR_UP, PadAction.CURSOR_DOWN)) < 0.3f) stickSpent = false;
		boolean dungeon = s instanceof GameScene && Dungeon.hero != null && Dungeon.level != null;
		if (dungeon && Practice.on()) practised = true;
		Window window = topWindow(s);
		WndPadLayout.settle(window);
		windows(window != null, dungeon);
		mouse(s, dungeon && window == null);
		ended(s, dungeon, window == null);
		if (window != null) pause.forget();
		if (window != null || inPane) {
			talk.forget();
			heal.forget();
			ranged.forget();
			hero.forget();
		}
		LockOn.byHand = dungeon && ControllerHandler.controllerActive && PadCursor.shown() && ToolRow.under() == null;
		if (window instanceof RadialMenu wheel) {
			wheel(pad, wheel);
			return;
		}
		wheelBy = window == null ? wheelBy : null; // it opens at the end of the frame
		cursor(pad, dungeon && window == null);
		if (window != null) window(pad, window);
		else if (dungeon) dungeon(pad);
		else menu(pad);
	}

	/** Marks what the mouse is on over the dungeon. Windows and menus do that for themselves. */
	private void mouse(Scene s, boolean here) {
		if (here && !ControllerHandler.controllerActive) {
			if (over == null || over.root() != s) over = new Focus(s, all -> all, all -> all);
			over.hover();
		} else if (over != null) {
			over.hide();
			if (over.root() != s) over = null;
		}
	}

	/** The buttons after the end of a run. What was going on until then is over. */
	private void ended(Scene s, boolean dungeon, boolean free) {
		boolean before = ended;
		ended = gameOver.frame(dungeon && !Dungeon.hero.isAlive() ? (GameScene) s : null, free && !inPane && ControllerHandler.controllerActive && !PadCursor.shown());
		if (!ended || before || !Controls.modern || !ControllerHandler.controllerActive) return;
		if (aiming()) GameScene.cancel();
		inPane = onRow = false;
		PadCursor.hide();
	}

	/** The game waits for a key to bind. A controller cannot give one, but it can press the window's buttons. */
	private static void keyQuestion(PadReader pad, Window w) {
		if (w == null || !ControllerHandler.controllerActive) return;
		WindowNav.focus(w);
		steps(pad);
		if (pad.pressed(PadAction.SELECT)) GameKeys.tapCode(WindowNav.PRESS);
		else if (pad.pressed(PadAction.BACK)) w.onBackPressed();
	}

	/** A window gets the frame, not the cursor. Afterwards the cursor is back on the quickslot it was on. */
	private void windows(boolean open, boolean dungeon) {
		if (open == inWindow) return;
		inWindow = open;
		if (open) {
			toolBefore = dungeon ? ToolRow.under() : null;
			paneBefore = inPane ? ControllerHandler.getControllerPointerPos() : null;
			if (!clicking) PadCursor.hide();
		} else {
			if (dungeon && toolBefore != null && toolBefore.button().isVisible()) PadCursor.to(toolBefore.button());
			// Back to the inventory, whether the item was used or only looked at. Aiming it comes first.
			if (dungeon && paneBefore != null && Dungeon.hero.isAlive() && !aiming()) {
				inPane = true;
				PadCursor.to(paneBefore);
			}
			toolBefore = null;
			paneBefore = null;
		}
	}

	private void releaseHeld(PadReader pad) {
		if (selectUp != null && !pad.held(PadAction.SELECT)) {
			selectUp.run();
			selectUp = null;
		}
		for (PadAction a : new ArrayList<>(sent)) {
			if (pad.held(a)) continue;
			GameKeys.send(gameAction(a), false);
			sent.remove(a);
		}
	}

	// ---- the cursor

	private void cursor(PadReader pad, boolean dungeon) {
		float x = pad.axis(PadAction.CURSOR_LEFT, PadAction.CURSOR_RIGHT), y = pad.axis(PadAction.CURSOR_UP, PadAction.CURSOR_DOWN);
		float far = spent(StickMath.magnitude(x, y, PadSettings.deadZone())), length = (float) Math.sqrt(x * x + y * y);
		if (far <= 0) {
			ControllerHandler.rightStickPosition.set(0, 0);
			pushed = 0;
			if (dungeon) leftAlone();
			return;
		}
		idle = 0;
		if (dungeon && !wanted() && (onRow || !PadCursor.shown()) && (pushed += Game.elapsed) < MEANT) {
			ControllerHandler.rightStickPosition.set(0, 0);
			return;
		}
		onRow = false;
		pointed = true;
		if (dungeon && aiming() && (ToolRow.under() != null || !PadCursor.shown())) PadCursor.to(aimAt()); // start where the shot would go
		else if (dungeon && !PadCursor.shown() && !inPane) PadCursor.toHero();
		else if (!PadCursor.shown()) PadCursor.to((Char) null);
		MenuNav.hideFrame();
		// The game ignores anything under 0.2.
		float speed = 0.3f + 0.7f * far;
		if (dungeon && Controls.modern && PadSettings.sticky() && aiming() && !examining() && Foes.underCursor()) speed = StickMath.sticky(speed);
		ControllerHandler.rightStickPosition.set(x / length * speed, y / length * speed);
	}

	/** Whether the cursor has something to do at once. With modern controls that is only aiming and the inventory. */
	private boolean wanted() { return !Controls.modern || aiming() || inPane || !Dungeon.hero.isAlive(); }

	/** With modern controls a cursor in the dungeon goes away when it is not moved for a while. A marked quickslot stays marked. */
	private void leftAlone() {
		if (wanted() || onRow || clicking || !PadCursor.shown()) idle = 0;
		else if ((idle += Game.elapsed) >= LEFT_ALONE) {
			PadCursor.hide();
			Camera.main.panFollow(Dungeon.hero.sprite, 5); // it may have moved the view
		}
	}

	/** Nothing, as long as the stick is still where it was when the wheel closed. */
	private float spent(float far) { return stickSpent ? 0 : far; }

	private void clickUnderCursor() {
		PadCursor.click(true);
		clicking = true;
		selectUp = () -> {
			PadCursor.click(false);
			clicking = false;
		};
	}

	// ---- menus and windows

	private void menu(PadReader pad) {
		MenuNav.attach();
		still();
		steps(pad);
		if (pad.pressed(PadAction.SELECT)) selectInMenu();
		MenuNav.refresh();
		if (pad.pressed(PadAction.BACK) && !MenuNav.letGo()) GameKeys.tap(SPDAction.BACK);
	}

	private void window(PadReader pad, Window w) {
		still();
		inPane = false;
		if (!ControllerHandler.controllerActive) {
			MenuNav.hideFrame();
			WindowNav.hover(w);
		} else if (!PadCursor.shown()) WindowNav.focus(w);
		steps(pad);
		if (w instanceof WndBag bag && bag(pad, bag)) return;
		int tab = pressed(pad, PadAction.BAG_LEFT, PadAction.BAG_RIGHT);
		if (tab == 0) tab = pressed(pad, PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT);
		if (tab != 0 && w instanceof WndTabbed) {
			changeTab((WndTabbed) w, tab);
			return;
		}
		if (pad.pressed(PadAction.SELECT)) {
			selectInMenu();
		} else if (pad.pressed(PadAction.BACK) || pad.pressed(PadAction.PAUSE)) {
			if (WindowNav.letGo(w)) return;
			GameKeys.tap(SPDAction.BACK);
		}
		if (pad.pressed(PadAction.HERO) && w instanceof WndHero) GameKeys.tap(SPDAction.HERO_INFO); // and closes this
		if (pad.pressed(PadAction.INVENTORY)) GameKeys.tap(SPDAction.INVENTORY); // closes the bag again
	}

	/** The bag as a window, on smaller interfaces: its parts and the quickslots work as in the inventory at the bottom. */
	private static boolean bag(PadReader pad, WndBag w) {
		int part = pressed(pad, PadAction.BAG_LEFT, PadAction.BAG_RIGHT);
		Spot at = WindowNav.current(w);
		if (part != 0) {
			// The list has no empty slots in it, so the place decides.
			List<Spot> slots = new ArrayList<>(WindowNav.spots(w));
			slots.removeIf(s -> !(s.item() instanceof InventorySlot));
			float top = WindowNav.wornRow(w);
			boolean worn = at != null && at.item() instanceof InventorySlot && at.item().top() <= top;
			for (Spot s : slots) {
				if (s.item().top() <= top == worn) continue;
				WindowNav.go(w, s);
				break;
			}
			return true;
		}
		if (!pad.pressed(PadAction.QUICKSWAP) || ((WndBagAccess) w).spdcoop$selector() != null) return false;
		if (at == null || !(at.item() instanceof InventorySlot s)) return true;
		if (QuickSlots.has(s.item())) QuickSlots.takeOut(s.item());
		else if (QuickSlots.fits(s.item())) {
			int free = PadSettings.wheel() ? -1 : QuickSlots.free();
			if (free >= 0) QuickSlotButton.set(free, s.item());
			else ItemWheel.put(s.item());
		}
		return true;
	}

	private static void steps(PadReader pad) {
		int dx = pad.step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), dy = pad.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		if (dx == 0 && dy == 0) return;
		float x = pad.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), y = pad.axis(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		// A slanted push is one step, not two.
		if (StickFilter.sideways(x, y)) dy = 0;
		else if (StickFilter.sideways(y, x)) dx = 0;
		if (dx == 0 && dy == 0) return;
		PadCursor.hide();
		if (dy != 0) GameKeys.tapCode(dy > 0 ? WindowNav.DOWN : WindowNav.UP);
		else GameKeys.tapCode(dx > 0 ? WindowNav.RIGHT : WindowNav.LEFT);
	}

	private void selectInMenu() {
		if (PadCursor.shown()) clickUnderCursor();
		else GameKeys.tapCode(WindowNav.PRESS);
	}

	/** The next bag, or the next tab of any other window that has them. */
	private static void changeTab(WndTabbed w, int dir) {
		List<?> tabs = ((WndTabbedAccess) w).spdcoop$tabs();
		if (tabs.size() < 2) return;
		WindowNav.startOver(w);
		int at = tabs.indexOf(selected(w));
		((ButtonAccess) tabs.get(Math.floorMod(Math.max(0, at) + dir, tabs.size()))).spdcoop$click();
	}

	/** The type of a tab is hidden, so an accessor cannot name it. */
	private static Object selected(WndTabbed w) {
		try {
			Field f = WndTabbed.class.getDeclaredField("selected");
			f.setAccessible(true);
			return f.get(w);
		} catch (ReflectiveOperationException e) {
			return null; // starts from the first tab
		}
	}

	// ---- the dungeon

	private void dungeon(PadReader pad) {
		InventoryPane pane = InventoryPaneAccess.spdcoop$instance();
		// Whoever plays with the mouse keeps it.
		if (pane == null || !pane.isVisible() || !ControllerHandler.controllerActive) {
			inPane = false;
			paneAfter = null;
		} else if (inPane && aiming() && !pane.isSelecting()) { // the inventory waits until that is done
			inPane = false;
			paneAfter = new PointF(ControllerHandler.getControllerPointerPos().x, ControllerHandler.getControllerPointerPos().y);
			onRow = ToolRow.under() != null;
			if (!onRow) PadCursor.hide();
		} else if (paneAfter != null && !aiming()) {
			if (Dungeon.hero.isAlive()) {
				inPane = true;
				PadCursor.to(paneAfter);
			}
			paneAfter = null;
		}
		aim();
		next();
		if (!inPane) putting = null;
		if (pane != null && pane.isVisible() && ControllerHandler.controllerActive && pane.isSelecting() && !inPane) enterPane(pane); // it waits for an item
		if (inPane) {
			if (PadSettings.dpadOnly()) walkBeside(pad);
			else still();
			if (pane(pad, pane)) return;
		} else if (ended) {
			still();
		} else if (!pickTarget(pad)) {
			walk(pad);
		}

		if (!Dungeon.hero.isAlive()) { // nowhere to walk: with friends about, this goes from one to the next
			if (!inPane && !ended) watchOthers(pad);
			int dy = ended && !inPane ? pad.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN) : 0;
			if (dy != 0) {
				PadCursor.hide();
				gameOver.move(dy);
			}
		}

		int slots = pressed(pad, PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT);
		if (slots != 0 && Dungeon.hero.isAlive()) alongTools(slots);
		inventoryButton(pad, pane);
		if (!Controls.modern && pad.pressed(PadAction.PAUSE)) GameScene.show(new WndGame());
		else if (pad.pressed(PadAction.BACK)) {
			if (back() && Controls.modern) talk.press();
		} else if (pad.pressed(PadAction.SELECT)) select();
		if (talk.frame(pad.held(PadAction.BACK), Game.elapsed) == TapHold.Did.HOLD || pad.pressed(PadAction.CHAT)) chat(); // the fallen may write too
		HeroControl control = HeroControls.get();
		if (Controls.modern) pauseButton(pad, control);
		if (inPane) return;
		if (pad.pressed(PadAction.QUICK)) openWheel(PadAction.QUICK);
		heroButton(pad);
		if (!Dungeon.hero.isAlive()) return; // the rest is for a hero who stands
		search(pad.pressed(PadAction.SEARCH));

		int foe = pressed(pad, PadAction.TARGET_LEFT, PadAction.TARGET_RIGHT);
		if (foe != 0) {
			boolean aiming = aiming();
			Char c = Foes.next(foe);
			if (c != null && aiming) PadCursor.to(c); // Select fires there
		}
		for (PadAction a : new PadAction[] {PadAction.ATTACK, PadAction.ABILITY, PadAction.JOURNAL, PadAction.ZOOM_IN, PadAction.ZOOM_OUT})
			if (pad.pressed(a)) hold(a);
		if (control != null) {
			healButton(pad, control);
			rangedButton(pad, control);
		}
		modeButton(pad, control);
	}

	/** A fallen hero needs neither steps, quickslots nor triggers, so all of them go from one friend to the next. */
	private static void watchOthers(PadReader pad) {
		int dir = pad.step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT);
		if (dir == 0) dir = pressed(pad, PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT);
		if (dir == 0) dir = pressed(pad, PadAction.HEAL, PadAction.RANGED);
		if (dir == 0) dir = pressed(pad, PadAction.BAG_LEFT, PadAction.BAG_RIGHT);
		HeroControl control = HeroControls.get();
		if (dir != 0 && control != null) control.watchNext(dir);
	}

	private void heroButton(PadReader pad) {
		if (!Controls.modern) {
			if (pad.pressed(PadAction.HERO)) hero();
			return;
		}
		if (pad.pressed(PadAction.HERO)) hero.press();
		switch (hero.frame(pad.held(PadAction.HERO), Game.elapsed)) {
			case TAP -> hero();
			case HOLD -> GameKeys.tap(SPDAction.JOURNAL); // opens at the page that flashes, if one does
			default -> {}
		}
	}

	private void pauseButton(PadReader pad, HeroControl control) {
		if (pad.pressed(PadAction.PAUSE)) pause.press();
		switch (pause.frame(pad.held(PadAction.PAUSE), Game.elapsed)) {
			case TAP -> GameScene.show(new WndGame());
			case HOLD -> {
				if (modes(control) && Dungeon.hero.isAlive()) switchMode(control);
				else GameScene.show(new WndGame());
			}
			default -> {}
		}
	}

	private static boolean modes(HeroControl control) { return control != null && control.realTime(); }

	/** The class ability or the item of the class with modern controls, and the attack mode with classic ones. */
	private void modeButton(PadReader pad, HeroControl control) {
		if (!pad.pressed(PadAction.MODE)) return;
		if (!Controls.modern) {
			if (modes(control)) switchMode(control);
		} else if (ActionIndicator.action != null) {
			GameKeys.tap(SPDAction.TAG_ACTION);
		} else if (!classItem(control)) {
			GLog.i("No ability is ready.");
		}
	}

	/** Without an ability the button uses the item of the hero's class, like the rogue's cloak. False if there is none. */
	private boolean classItem(HeroControl control) {
		Item item = ClassItem.of(Dungeon.hero);
		if (item == null) return false;
		if (aiming()) return true; // it is in hand already
		if (item.usesTargeting) {
			leaveSlots();
			firstTarget();
		}
		if (control != null) return control.classItem();
		if (Dungeon.hero.ready) item.execute(Dungeon.hero);
		return true;
	}

	private static void switchMode(HeroControl control) { control.attackMode(control.attackMode() == AttackMode.AUTO ? AttackMode.MANUAL : AttackMode.AUTO); }

	private void healButton(PadReader pad, HeroControl control) {
		if (pad.pressed(PadAction.HEAL)) heal.press();
		switch (heal.frame(pad.held(PadAction.HEAL), Game.elapsed)) {
			case TAP -> control.heal();
			case HOLD -> {
				wheelBy = PadAction.HEAL;
				control.healWheel();
			}
			default -> {}
		}
	}

	/**
	 * A tap takes the current item in hand and locks on, holding it opens the wheel. While a throw is going on
	 * it throws as it goes down.
	 */
	private void rangedButton(PadReader pad, HeroControl control) {
		if (pad.pressed(PadAction.RANGED)) {
			if (aiming()) {
				if (examining()) return;
				if (!LockOn.byHand) fire(-1);
				else if (pointed) clickUnderCursor();
			} else if (!control.rangedAgain()) {
				ranged.press();
			}
		}
		switch (ranged.frame(pad.held(PadAction.RANGED), Game.elapsed)) {
			case TAP -> {
				leaveSlots();
				firstTarget();
				control.ranged();
			}
			case HOLD -> {
				wheelBy = PadAction.RANGED;
				leaveSlots();
				control.rangedWheel();
			}
			default -> {}
		}
	}

	/** The quickslot used before has nothing to do with what is thrown now, and a cursor left in the dungeon does not aim it. */
	private void leaveSlots() {
		usedSlot = -1;
		burst = fireSoon = again = false;
		aimFor = 0;
		aimedFrom = null;
		if (PadCursor.shown() && ToolRow.under() == null) PadCursor.hide();
	}

	/** The enemy the left stick points at, or did until just now. */
	private void firstTarget() { if (sinceWay < WAY) Foes.first(wayX, wayY); }

	/**
	 * While something is aimed the left stick goes from enemy to enemy. The hero cannot walk then: in the
	 * original the stick only calls the shot off. It still does with no enemy in sight.
	 */
	private boolean pickTarget(PadReader pad) {
		HeroControl control = HeroControls.get();
		if (!ControllerHandler.controllerActive || !aiming() || examining() || Foes.best() == null || control != null && !control.locksOn()) return false;
		still();
		float x = pad.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), y = pad.axis(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		if (x * x + y * y < 0.09f) walkedIn = false;
		if (walkedIn || stickSpent) return true;
		if (pad.step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT) == 0 && pad.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN) == 0) return true;
		if (LockOn.byHand) PadCursor.hide(); // back to the enemy it was on
		else Foes.toward(x, y);
		return true;
	}

	private void hero() {
		// With points to give out, that is what the window is wanted for.
		for (int tier = 1; tier <= Talent.MAX_TALENT_TIERS; tier++) if (Dungeon.hero.talentPointsAvailable(tier) > 0) WndHero.lastIdx = 1;
		GameKeys.tap(SPDAction.HERO_INFO);
	}

	/** Searches at once, or as soon as the hero has finished their step. */
	private void search(boolean asked) {
		if (asked) searchFor = SEARCH_WAITS;
		if (searchFor <= 0) return;
		searchFor -= Game.elapsed;
		if (!Dungeon.hero.ready || !Dungeon.hero.isAlive()) return;
		searchFor = 0;
		if (aiming()) GameScene.cancel();
		Dungeon.hero.search(true);
	}

	// ---- the wheel of quick items

	private void openWheel(PadAction by) {
		if (aiming()) GameScene.cancel();
		wheelBy = by;
		ItemWheel.open();
	}

	/**
	 * A stick or the D-pad points at an item, Select uses it and Attack puts another one in its place. The
	 * button that opened the wheel can also be held meanwhile; letting it go uses the item that is pointed at.
	 */
	private void wheel(PadReader pad, RadialMenu w) {
		still();
		PadCursor.hide();
		float x = pad.axis(PadAction.CURSOR_LEFT, PadAction.CURSOR_RIGHT), y = pad.axis(PadAction.CURSOR_UP, PadAction.CURSOR_DOWN);
		if (x * x + y * y < 0.25f) {
			x = pad.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT);
			y = pad.axis(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		}
		float length = (float) Math.sqrt(x * x + y * y);
		if (length < 0.5f) ControllerHandler.rightStickPosition.set(0, 0);
		else ControllerHandler.rightStickPosition.set(x / length, y / length);

		boolean letGo = wheelBy != null && !pad.held(wheelBy);
		if (letGo) wheelBy = null;
		if (pad.pressed(PadAction.BACK) || pad.pressed(PadAction.PAUSE)) {
			rest();
			w.onBackPressed();
		} else if (pad.pressed(PadAction.ATTACK)) {
			choose(w, true);
		} else if (pad.pressed(PadAction.SELECT) || letGo) {
			choose(w, false);
		}
	}

	private void choose(RadialMenu w, boolean other) {
		int at = ((WheelAccess) w).spdcoop$selected();
		if (at < 0) return;
		rest();
		stickSpent = true;
		w.hide();
		if (!other && w instanceof ItemWheel i && !i.putting()) mark(at); // another slot is in use now
		w.onSelect(at, other);
	}

	/**
	 * Leaves the cursor on this quickslot, as if L1 or R1 had gone there: Select then uses it again. With modern
	 * controls only what is aimed, so that Select does not drink a second potion when it was meant to attack.
	 */
	private void mark(int slot) {
		toolBefore = null; // the cursor goes there when the wheel is gone
		Item item = ItemWheel.usable(slot);
		if (item == null || Controls.modern && !item.usesTargeting) return;
		for (ToolRow.Tool t : ToolRow.quick()) {
			if (t.slot() != slot) continue;
			toolBefore = lastTool = aimedFrom = t;
			onRow = true;
			settle = 0;
			PadCursor.to(t.button());
			return;
		}
	}

	/** The key goes down now and comes up when the button does, so that holding works too. */
	private void hold(PadAction a) {
		GameKeys.send(gameAction(a), true);
		if (!sent.contains(a)) sent.add(a);
	}

	private static GameAction gameAction(PadAction a) {
		return switch (a) {
			case ATTACK -> SPDAction.TAG_ATTACK;
			case MODE -> SPDAction.WAIT;
			case ABILITY -> SPDAction.TAG_ACTION;
			case JOURNAL -> SPDAction.JOURNAL;
			case ZOOM_IN -> SPDAction.ZOOM_IN;
			case ZOOM_OUT -> SPDAction.ZOOM_OUT;
			default -> throw new IllegalArgumentException(a.name());
		};
	}

	private void walk(PadReader pad) {
		float x = pad.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), y = pad.axis(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		if (stickSpent) {
			still();
			return;
		}
		if (StickMath.magnitude(x, y, PadSettings.deadZone()) > 0) {
			wayX = x;
			wayY = y;
			sinceWay = 0;
		}
		ControllerHandler.leftStickPosition.set(x, y);
		// The hero walks off: a cursor left behind in the dungeon means nothing. One on the toolbar stays.
		if (StickMath.magnitude(x, y, PadSettings.deadZone()) > 0 && PadCursor.shown() && ToolRow.under() == null
				&& ControllerHandler.rightStickPosition.isZero()) PadCursor.hide();
	}

	/** The left stick walks and the inventory keeps the cursor. */
	private void walkBeside(PadReader pad) {
		if (stickSpent) still();
		else ControllerHandler.leftStickPosition.set(pad.stick(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), pad.stick(PadAction.MOVE_UP, PadAction.MOVE_DOWN));
	}

	/** What moves through the open inventory. */
	private static PadReader mover(PadReader pad) { return PadSettings.dpadOnly() ? pad.buttons() : pad; }

	private static void still() { ControllerHandler.leftStickPosition.set(0, 0); }

	private void select() {
		if (ended && !PadCursor.shown() && (gameOver.marked() || gameOver.fresh())) {
			if (!gameOver.fresh()) gameOver.press();
			return;
		}
		if (sincePress >= SPAM) burst = false;
		sincePress = 0;
		if (settle > 0) { // still meant for the item that is used up
			settle = settleFor;
			return;
		}
		ToolRow.Tool tool = ToolRow.under();
		int slot = tool == null ? -1 : tool.slot();
		HeroControl control = HeroControls.get();
		if (!aiming() && tool == null && !PadCursor.shown() && control != null && control.rangedAgain()) return; // goes on with what the ranged button began
		if (aiming() && (slot >= 0 || !PadCursor.shown())) {
			fire(slot);
		} else if (aimFor > 0 && !aiming()) {
			fireSoon = true; // pressed twice in a row, while the hero still finishes a step
		} else if (slot >= 0) {
			if (onRow) aimedFrom = tool;
			use(slot);
			if (burst && Alike.thrown(ItemWheel.usable(slot)) && (shotAt != null ? Foes.inSight(shotAt) : shotCell >= 0)) fireSoon = again = true;
		} else if (tool != null && tool.kind() == ToolRow.Kind.INVENTORY) {
			inventory(InventoryPaneAccess.spdcoop$instance());
		} else if (PadCursor.shown()) {
			clickUnderCursor(); // search and wait too: held down, they search and rest
		} else if (!Dungeon.hero.isAlive()) {
			PadCursor.to((Char) null); // to reach the buttons that are there now
		} else if (Foes.best() != null) {
			Char c = Foes.best();
			if (Dungeon.hero.canAttack(c)) {
				GameKeys.send(SPDAction.TAG_ATTACK, true);
				selectUp = () -> GameKeys.send(SPDAction.TAG_ATTACK, false);
			} else {
				GameScene.handleCell(c.pos); // walk up to it, as a click would
			}
		} else if (Rock.beside() >= 0) {
			GameScene.handleCell(Rock.beside());
		} else {
			GameScene.handleCell(Dungeon.hero.pos); // pick up, use the stairs, or trample the grass
		}
	}

	/**
	 * Uses what is in a quickslot, or picks something for an empty one. What has to be aimed is aimed at an
	 * enemy at once, so that the next press can fire. The key goes down and up again: a slot that is held
	 * asks for another item, and the next press would then put that in its place.
	 */
	void use(int slot) {
		if (ControllerHandler.controllerActive) firstTarget();
		Char c = ControllerHandler.controllerActive ? Foes.toAim() : null;
		if (c != null) QuickSlotButton.target(c);
		Item item = Dungeon.quickslot.getItem(slot);
		aimFor = item != null && item.usesTargeting && ControllerHandler.controllerActive ? AIM_WAITS : 0;
		fireSoon = again = false;
		usedSlot = slot;
		GameKeys.tap(GameKeys.slot(slot));
	}

	/** Something is about to be done to this cell. Remembers where to throw again. */
	void shot(int cell) {
		if (!aiming() || examining() || usedSlot < 0 || !Alike.thrown(Dungeon.quickslot.getItem(usedSlot))) return;
		Char there = firingAt != null ? firingAt : Actor.findChar(cell);
		shotAt = Foes.inSight(there) ? there : null;
		shotCell = shotAt == null ? cell : -1;
		burst = true;
	}

	/** Marks the next item of the kind when the marked one is used up, and goes on with what was already asked for. */
	private void next() {
		if (usedSlot < 0 || aiming() || !Dungeon.quickslot.isPlaceholder(usedSlot)) return;
		int from = usedSlot, to = PadSettings.nextAlike() && !inPane ? Alike.next(from) : -1;
		if (to < 0 && Refill.fill(from)) to = from;
		usedSlot = -1;
		QuickSlotButton.cancel(); // a press that came too late may have left its crosshair there
		ToolRow.Tool at = onRow ? ToolRow.under() : null;
		if (at == null || at.slot() != from) return;
		if (to < 0) { // more presses of the same burst would ask for another item for the slot
			settle = settleFor = SPAM + SETTLE; // a throw takes about a second, and so do the presses
			aimFor = 0;
			return;
		}
		for (ToolRow.Tool t : ToolRow.quick()) {
			if (t.slot() != to) continue;
			lastTool = t;
			PadCursor.to(t.button());
			if (aimFor > 0 && Alike.thrown(Dungeon.quickslot.getItem(to))) {
				boolean soon = fireSoon, same = again;
				aimedFrom = t;
				use(to);
				fireSoon = soon;
				again = same;
			} else {
				aimFor = 0;
				if (!Alike.thrown(Dungeon.quickslot.getItem(to))) settle = settleFor = SETTLE;
			}
			return;
		}
	}

	/** Fires when that was asked for early, and marks the slot again once its item has been aimed. */
	private void aim() {
		if (aiming()) {
			if (!aimed) aimBegins();
			aimed = true;
			aimFor = 0;
			// Whoever was thrown at may be gone by now: then it is aimed as usual.
			if (fireSoon && !examining() && !(again && shotAt != null && !Foes.inSight(shotAt))) fire(-1);
			fireSoon = again = false;
			return;
		}
		if (aimFor > 0) aimFor -= Game.elapsed;
		if (aimFor <= 0) fireSoon = again = false;
		if (!aimed) return;
		aimed = false;
		if (!wanted() && !clicking && PadCursor.shown() && ToolRow.under() == null) PadCursor.hide(); // it was only for aiming
		if (aimedFrom != null && !inPane && ToolRow.under() == null && Dungeon.hero.isAlive() && aimedFrom.button().isVisible()) {
			PadCursor.to(aimedFrom.button());
			onRow = true;
		}
		aimedFrom = null;
	}

	private void aimBegins() {
		walkedIn = true;
		pointed = false;
		if (!ControllerHandler.controllerActive || examining()) return;
		Char c = Foes.best();
		HeroControl control = HeroControls.get();
		if (control != null && control.rangedAims() && (c == null || !control.locksOn())) {
			onRow = false;
			PadCursor.toHero(); // to be aimed by hand
		} else if (c != null && c != QuickSlotButton.lastTarget) {
			QuickSlotButton.target(c); // the one that is marked is the one that is hit
		}
	}

	/** Fires what is being aimed without aiming any further. With nobody to hit it is put away again. */
	private void fire(int slot) {
		HeroControl control = HeroControls.get();
		if (control != null && control.rangedAims()) {
			control.rangedAgain();
			return;
		}
		if (QuickSlotButton.targetingSlot >= 0) slot = QuickSlotButton.targetingSlot;
		if (again && shotAt == null) {
			GameScene.handleCell(shotCell);
			return;
		}
		Char c = again ? shotAt : Foes.best();
		if (c == null) {
			GameScene.cancel();
			return;
		}
		Item item = slot >= 0 ? Dungeon.quickslot.getItem(slot) : null;
		int cell = item == null ? QuickSlotButton.autoAim(c) : QuickSlotButton.autoAim(c, item);
		if (cell < 0) Pads.refuse(); // something will stop it
		firingAt = c; // the cell may be beside them
		GameScene.handleCell(cell >= 0 ? cell : c.pos);
		firingAt = null;
	}

	/** True if there was nothing to go back from. */
	private boolean back() {
		burst = false;
		if (aiming()) {
			GameScene.cancel();
		} else if (inPane) {
			closePane();
		} else if (PadCursor.shown()) {
			PadCursor.hide();
		} else if (Dungeon.hero.curAction != null || Dungeon.hero.resting) {
			GameScene.cancel();
		} else {
			closePane(); // it may still be open from before
			return true;
		}
		return false;
	}

	private static void chat() { if (Talk.open != null && Talk.company.getAsBoolean() && !GameScene.showingWindow()) Talk.open.run(); }

	/** An item or ability waits for a cell (the usual listener asks for nothing). */
	static boolean aiming() {
		CellSelector s = GameSceneAccess.spdcoop$cellSelector();
		return s != null && s.listener != null && s.listener.prompt() != null;
	}

	private static Char aimAt() {
		Char c = Foes.best();
		return c != null ? c : Dungeon.hero;
	}

	// ---- the toolbar

	/** Marks the next quickslot. The first time it starts at the first one. */
	private void alongTools(int dir) {
		List<ToolRow.Tool> row = ToolRow.quick();
		if (row.isEmpty()) return;
		int at = -1, last = -1;
		for (int i = 0; i < row.size(); i++) {
			ToolRow.Tool t = row.get(i);
			if (!inPane && PadCursor.over(t.button())) at = i;
			if (lastTool != null ? t.kind() == lastTool.kind() && t.slot() == lastTool.slot() : t.slot() == 0) last = i;
		}
		boolean[] all = new boolean[row.size()];
		Arrays.fill(all, true);
		if (aiming()) GameScene.cancel(); // something else is wanted
		inPane = false;
		onRow = true;
		aimedFrom = null;
		aimFor = settle = 0;
		burst = false;
		lastTool = row.get(SlotWalk.next(all, at, last, dir));
		PadCursor.to(lastTool.button());
	}

	// ---- the inventory

	private void inventoryButton(PadReader pad, InventoryPane pane) {
		if (pad.pressed(PadAction.INVENTORY)) {
			if (inPane) inventory(pane);
			else inventory.press();
		}
		switch (inventory.frame(pad.held(PadAction.INVENTORY), Game.elapsed)) {
			case TAP -> inventory(pane);
			case HOLD -> openWheel(PadAction.INVENTORY);
			default -> {}
		}
	}

	private void inventory(InventoryPane pane) {
		if (SPDSettings.interfaceSize() < 2 || pane == null) {
			GameKeys.tap(SPDAction.INVENTORY); // the bag is a window
		} else if (inPane) {
			closePane();
		} else {
			if (!pane.visible) GameScene.toggleInvPane();
			if (aiming()) GameScene.cancel();
			enterPane(pane);
		}
	}

	private void enterPane(InventoryPane pane) {
		inPane = true;
		List<Button> all = slots(pane);
		if (!all.isEmpty()) PadCursor.to(all.get(HighlightNav.nearestTopLeft(WindowNav.boxes(all))));
	}

	/** What moving goes through. The buttons of the bags are left out: L1 and R1 are for those. */
	private static List<Button> slots(InventoryPane pane) {
		List<Button> all = WindowNav.buttonsIn(pane);
		all.removeAll(((InventoryPaneAccess) pane).spdcoop$bags());
		return all;
	}

	/** Puts the inventory away. */
	private void closePane() {
		InventoryPane pane = InventoryPaneAccess.spdcoop$instance();
		leavePane();
		if (pane != null && pane.visible) GameScene.toggleInvPane();
	}

	private void leavePane() {
		inPane = false;
		PadCursor.hide();
	}

	/** The parts of the open inventory that L2 and R2 go between. */
	private enum Part { ROW, WORN, ITEMS }

	private static List<Button> buttons(InventoryPane pane, Part part) {
		if (part == Part.ROW) {
			List<Button> out = new ArrayList<>();
			for (ToolRow.Tool t : ToolRow.shown()) if (t.kind() == ToolRow.Kind.SLOT) out.add((Button) t.button());
			return out;
		}
		InventoryPaneAccess p = (InventoryPaneAccess) pane;
		List<Button> out = new ArrayList<>(part == Part.WORN ? p.spdcoop$worn() : p.spdcoop$items());
		out.removeIf(b -> !b.visible);
		return out;
	}

	/** The part the cursor is in, or null. The buttons of the bags belong to none. */
	private static Part partUnder(InventoryPane pane) {
		for (Part p : Part.values()) for (Button b : buttons(pane, p)) if (PadCursor.over(b)) return p;
		return null;
	}

	/** What the cursor is on in the open inventory, or null. */
	Component paneButton() {
		InventoryPane pane = InventoryPaneAccess.spdcoop$instance();
		if (!inPane || pane == null || !pane.isVisible()) return null;
		ToolRow.Tool t = ToolRow.under();
		if (t != null && t.kind() == ToolRow.Kind.SLOT) return t.button();
		for (Button b : WindowNav.buttonsIn(pane)) if (PadCursor.over(b)) return b;
		return null;
	}

	/** All the slots of the part it is in. */
	List<Button> panePart() {
		InventoryPane pane = InventoryPaneAccess.spdcoop$instance();
		Part p = pane == null ? null : partUnder(pane);
		return p == null ? List.of() : buttons(pane, p);
	}

	/** What has the corners round it: a slot of the open inventory, or the quickslot that L1 or R1 marked. */
	Component marked() {
		if (inPane) return paneButton();
		ToolRow.Tool t = onRow ? ToolRow.under() : null;
		return t != null && t.quick() ? t.button() : null;
	}

	/** Everything that belongs together with that. Of the quickslots it is one row: the last may be shorter. */
	List<Button> markedPart() {
		Component at = marked();
		List<Button> row = buttonsOfRow();
		if (!(at instanceof Button) || !row.contains(at)) return inPane ? panePart() : List.of();
		row.removeIf(b -> b.top() != at.top());
		return row;
	}

	boolean putting() { return putting != null; }

	/** For the row of tips. */
	PadTips.Pane paneState() {
		if (topWindow(Game.scene()) instanceof WndBag w) {
			Spot in = WindowNav.current(w);
			Item item = in != null && in.item() instanceof InventorySlot s ? s.item() : null;
			return new PadTips.Pane(false, item != null, QuickSlots.has(item), QuickSlots.fits(item), true);
		}
		Component at = paneButton();
		if (at == null) return PadTips.Pane.NONE;
		HeroControl control = HeroControls.get();
		boolean canWait = control == null || control.canWait();
		ToolRow.Tool t = ToolRow.under();
		Item item = t != null && t.slot() >= 0 ? Dungeon.quickslot.getItem(t.slot()) : at instanceof InventorySlot s ? s.item() : null;
		return new PadTips.Pane(t != null, item != null, QuickSlots.has(item), QuickSlots.fits(item), canWait);
	}

	/**
	 * In the inventory at the bottom of the screen the cursor goes from slot to slot, the row of quickslots
	 * above it included. True if that was all.
	 */
	private boolean pane(PadReader pad, InventoryPane pane) {
		if (putting != null) {
			put(pad, pane);
			return true;
		}
		boolean selecting = pane.isSelecting();
		int bag = pressed(pad, PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT);
		if (bag != 0) {
			changeBag(pane, bag);
			return true;
		}
		int part = pressed(pad, PadAction.BAG_LEFT, PadAction.BAG_RIGHT);
		if (part != 0) {
			changePart(pane, part);
			return true;
		}
		if (selecting && pad.pressed(PadAction.BACK)) {
			GameKeys.tap(SPDAction.BACK); // picks nothing
			leavePane();
			return true;
		}
		if (!selecting && pad.pressed(PadAction.SEARCH)) {
			examine();
			return true;
		}
		if (!selecting && pad.pressed(PadAction.MODE)) hold(PadAction.MODE);
		PadReader mover = mover(pad);
		int dx = stickSpent ? 0 : mover.step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), dy = stickSpent ? 0 : mover.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		List<Button> all = slots(pane);
		if (all.isEmpty()) return false;
		if (!selecting) all.addAll(buttons(pane, Part.ROW));
		Part in = partUnder(pane);
		if (selecting && in == Part.ROW) { // the item to pick is in the bag
			goTo(pane, Part.ITEMS);
			return true;
		}
		if (in != null && PadSettings.stay()) {
			all.retainAll(buttons(pane, in));
			if (all.isEmpty()) return false; // an empty bag: only L2, R2, L1 and R1 lead out of it
		}
		int at = -1;
		for (int i = 0; i < all.size(); i++) if (PadCursor.over(all.get(i))) at = i;
		if (in != null) places.put(in, all.get(Math.max(0, at)));
		if (at >= 0 && !selecting && pad.pressed(PadAction.QUICKSWAP)) {
			toggleQuick(all.get(at));
			return true;
		}
		if (at < 0 && (!PadCursor.shown() || dx != 0 || dy != 0)) {
			PadCursor.to(nearest(all)); // the item that was there may be used up
			return false;
		}
		if (dx == 0 && dy == 0) return false;
		int to = HighlightNav.next(WindowNav.boxes(all), at, dy != 0 ? 0 : dx, dy);
		if (to >= 0) PadCursor.to(all.get(to));
		return false;
	}

	/** To the next part, and there to where the cursor was the last time. */
	private void changePart(InventoryPane pane, int dir) {
		List<Part> parts = new ArrayList<>();
		for (Part p : Part.values()) if (!(p == Part.ROW && pane.isSelecting()) && !buttons(pane, p).isEmpty()) parts.add(p);
		if (parts.isEmpty()) return;
		int at = parts.indexOf(partUnder(pane));
		if (at < 0) at = parts.indexOf(Part.WORN); // on the button of a bag, which is next to those
		goTo(pane, parts.get(Math.floorMod(at + dir, parts.size())));
	}

	private void goTo(InventoryPane pane, Part part) {
		List<Button> there = buttons(pane, part);
		Button last = places.get(part);
		if (!there.isEmpty()) PadCursor.to(there.contains(last) ? last : there.get(0));
	}

	/** An item goes to a quickslot or out of it again, and a quickslot is emptied or gets an item. */
	private void toggleQuick(Button b) {
		if (b instanceof InventorySlot s) {
			if (QuickSlots.has(s.item())) QuickSlots.takeOut(s.item());
			else if (QuickSlots.fits(s.item())) putAway(s.item(), b);
			return;
		}
		ToolRow.Tool t = ToolRow.under();
		if (t == null || t.slot() < 0) return;
		if (Dungeon.quickslot.getItem(t.slot()) != null) QuickSlots.takeOut(t.slot());
		else QuickSlots.choose(t.slot());
	}

	/** With only the wheel the player always picks the slot, otherwise just when all are full. */
	private void putAway(Item item, Button from) {
		int free = QuickSlots.free();
		if (PadSettings.wheel() || buttonsOfRow().isEmpty()) {
			ItemWheel.put(item);
		} else if (free >= 0) {
			QuickSlotButton.set(free, item);
		} else {
			putting = item;
			puttingFrom = from;
			goTo(InventoryPaneAccess.spdcoop$instance(), Part.ROW);
		}
	}

	private static List<Button> buttonsOfRow() { return buttons(null, Part.ROW); }

	/** The row is full, and the player picks what makes room. */
	private void put(PadReader pad, InventoryPane pane) {
		List<Button> row = buttonsOfRow();
		ToolRow.Tool t = ToolRow.under();
		boolean done = pad.pressed(PadAction.SELECT) || pad.pressed(PadAction.QUICKSWAP);
		if (done && t != null && t.slot() >= 0) QuickSlotButton.set(t.slot(), putting);
		if (done || pad.pressed(PadAction.BACK) || pad.pressed(PadAction.INVENTORY) || row.isEmpty() || putting.quantity() <= 0) {
			putting = null;
			if (puttingFrom.isVisible()) PadCursor.to(puttingFrom);
			return;
		}
		PadReader mover = mover(pad);
		int dx = mover.step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), dy = mover.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN), at = -1;
		for (int i = 0; i < row.size(); i++) if (PadCursor.over(row.get(i))) at = i;
		if (at < 0) PadCursor.to(row.get(0));
		else if (dx != 0 || dy != 0) {
			int to = HighlightNav.next(WindowNav.boxes(row), at, dy != 0 ? 0 : dx, dy);
			if (to >= 0) PadCursor.to(row.get(to));
		}
	}

	// ---- the toolbar's search button from the inventory

	/** Presses it: the player picks something to look at, or presses again and searches. */
	private void examine() {
		if (!(Game.scene() instanceof GameToolbarAccess g) || !Dungeon.hero.ready) return;
		PointF from = ControllerHandler.getControllerPointerPos();
		if (!(ToolRow.field(g.spdcoop$toolbar(), "btnSearch") instanceof Button b)) return;
		((ButtonAccess) (Object) b).spdcoop$click();
		if (!examining()) return;
		inPane = false;
		paneAfter = new PointF(from.x, from.y);
		PadCursor.toHero();
	}

	static boolean examining() { return Game.scene() instanceof GameToolbarAccess g && g.spdcoop$toolbar() != null && g.spdcoop$toolbar().examining; }

	/** The one nearest to the cursor, or the first if there is no cursor. */
	private static Button nearest(List<Button> all) {
		if (!PadCursor.shown()) return all.get(HighlightNav.nearestTopLeft(WindowNav.boxes(all)));
		Button best = null;
		float least = Float.MAX_VALUE;
		PointF at = ControllerHandler.getControllerPointerPos();
		for (Button b : all) {
			PointF p = b.camera().screenToCamera((int) at.x, (int) at.y);
			float d = Math.abs(b.centerX() - p.x) + Math.abs(b.centerY() - p.y);
			if (d >= least) continue;
			least = d;
			best = b;
		}
		return best;
	}

	private static void changeBag(InventoryPane pane, int dir) {
		List<Button> bags = new ArrayList<>();
		for (Object b : ((InventoryPaneAccess) pane).spdcoop$bags()) if (((Button) b).visible) bags.add((Button) b);
		int count = bags.size(), at = Dungeon.hero.belongings.getBags().indexOf(InventoryPane.lastBag);
		if (count < 2) return;
		// Another item is under the cursor now, which the game would only notice once the cursor moves.
		for (Button b : WindowNav.buttonsIn(pane)) if (PadCursor.over(b)) b.killTooltip();
		((ButtonAccess) bags.get(Math.floorMod(Math.max(0, at) + dir, count))).spdcoop$click();
	}

	// ---- helpers

	private static int pressed(PadReader pad, PadAction less, PadAction more) {
		return (pad.pressed(more) ? 1 : 0) - (pad.pressed(less) ? 1 : 0);
	}

	static Window topWindow(Scene s) {
		ArrayList<Gizmo> members = ((GroupAccess) s).spdcoop$members();
		for (int i = members.size() - 1; i >= 0; i--) if (members.get(i) instanceof Window w) return w;
		return null;
	}
}
