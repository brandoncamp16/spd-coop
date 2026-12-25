package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.MenuPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.badlogic.gdx.Input;
import com.watabou.input.GameAction;
import com.watabou.input.KeyBindings;
import com.watabou.input.KeyEvent;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.utils.Point;
import com.watabou.utils.Signal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.api.Controls;
import spdcoop.api.HeroControls;
import spdcoop.realtime.ClassButton;
import spdcoop.realtime.Combat;
import spdcoop.realtime.Heal;
import spdcoop.realtime.HoldKey;
import spdcoop.realtime.Lock;
import spdcoop.realtime.NextInput;
import spdcoop.realtime.QuickKeys;
import spdcoop.realtime.Ranged;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.Settings;
import spdcoop.realtime.TargetView;
import spdcoop.realtime.TurnsLeft;
import spdcoop.realtime.WarmUp;
import spdcoop.realtime.ui.AttackModeButton;
import spdcoop.realtime.ui.CombatBorder;
import spdcoop.realtime.ui.HealBox;
import spdcoop.realtime.ui.LockMark;
import spdcoop.realtime.ui.RangedBox;
import spdcoop.realtime.ui.TurnCircle;
import spdcoop.realtime.ui.TurnList;
import spdcoop.realtime.ui.TurnTrack;

@Mixin(GameScene.class)
public abstract class GameSceneMixin extends PixelScene {
	@Shadow private MenuPane menu;
	@Shadow private StatusPane status;
	@Shadow private InventoryPane inventory;
	@Shadow private static Thread actorThread;
	@Shadow private Group overFogEffects;

	@Unique private AttackModeButton spdcoop$modeButton;
	@Unique private Signal.Listener<KeyEvent> spdcoop$keys;

	/** In real time the clock runs on the render thread; the original actor thread is never started. */
	@Redirect(method = "update", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/Actor;processing()Z"))
	private boolean spdcoop$drive() {
		if (TurnsLeft.counts()) TurnsLeft.frame(Game.elapsed);
		HoldKey.HEAL.frame(Game.elapsed);
		HoldKey.RANGED.frame(Game.elapsed);
		Ranged.frame(Game.elapsed);
		if (RealTime.replica != null) {
			RealTime.replicaTime += Game.elapsed;
			RealTime.replica.run();
			return true;
		}
		if (!RealTime.active()) return Actor.processing();
		if (!(Settings.pauseInMenus() && GameScene.showingWindow())) RealTime.frame(Game.elapsed);
		if (!GameScene.showingWindow()) NextInput.frame(Game.elapsed);
		if (!GameScene.showingWindow()) QuickKeys.frame(Game.elapsed, n -> spdcoop$useSlot(n));
		return true;
	}

	/** What a click on that quickslot would do: use its item, or pick one for it when it is empty. */
	@Unique
	private static void spdcoop$useSlot(int n) {
		if (n == QuickKeys.HEAL) {
			Heal.again();
			return;
		}
		if (n == QuickKeys.RANGED) {
			Ranged.start();
			return;
		}
		if (n == QuickKeys.ABILITY) {
			ActionIndicator.Action ability = ActionIndicator.action;
			if (ability != null) ability.doAction(); // what it needed may be gone by now
			return;
		}
		if (n == QuickKeys.CLASS_ITEM) {
			ClassButton.press();
			return;
		}
		QuickSlotButton b = QuickSlotButtonAccess.spdcoop$quickslots()[n];
		if (b == null) return;
		Button what = Dungeon.quickslot.isNonePlaceholder(n) ? ((QuickSlotButtonAccess) b).spdcoop$itemSlot() : b;
		((ButtonPress) what).spdcoop$press();
	}

	/** Whether the toolbar has that slot. The player may have fewer than there could be. */
	@Unique
	private static boolean spdcoop$there(int n) {
		QuickSlotButton[] all = QuickSlotButtonAccess.spdcoop$quickslots();
		return n < all.length && all[n] != null && all[n].isVisible();
	}

	@Unique
	private static int spdcoop$slotFor(GameAction action) {
		GameAction[] slots = {SPDAction.QUICKSLOT_1, SPDAction.QUICKSLOT_2, SPDAction.QUICKSLOT_3, SPDAction.QUICKSLOT_4, SPDAction.QUICKSLOT_5, SPDAction.QUICKSLOT_6};
		for (int i = 0; i < slots.length; i++) if (slots[i] == action) return i;
		// The quickslots mod gives its extra slots actions named after the slot they press.
		String name = action == null ? "" : action.name();
		if (name.startsWith("quickslot_")) {
			try {
				int n = Integer.parseInt(name.substring(10));
				if (n > 6) return n - 1;
			} catch (NumberFormatException e) {
				// Not a number after the prefix; nothing to do.
			}
		}
		return -1;
	}

	@Inject(method = "create", at = @At("TAIL"))
	private void spdcoop$start(CallbackInfo ci) {
		boolean on = Settings.realTime() || RealTime.replica != null;
		if (on && actorThread != null && actorThread.isAlive()) GameScene.endActorThread();
		RealTime.start(on);
		if (on) WarmUp.begin();

		spdcoop$modeButton = new AttackModeButton();
		spdcoop$modeButton.camera = uiCamera;
		// Below the menu, 21 high; the enemy count that used to sit here now goes under this button (MenuPaneMixin).
		spdcoop$modeButton.setRect(menu.left(), menu.top() + 22, AttackModeButton.WIDTH, AttackModeButton.HEIGHT);
		spdcoop$modeButton.visible = spdcoop$modeButton.active = on;
		add(spdcoop$modeButton);

		TurnTrack track = new TurnTrack();
		track.camera = uiCamera;
		// Below the enemy count, which is 16 high.
		track.setRect(menu.left() + AttackModeButton.WIDTH - TurnTrack.WIDTH, menu.top() + 21 + AttackModeButton.HEIGHT + 1 + 16 + 2, TurnTrack.WIDTH, 0);
		add(track);

		TurnList list = new TurnList();
		list.camera = uiCamera;
		// Top left, below the status pane on the screens that have it there. Friends' portraits push it down.
		list.setPos(status.left() + TurnList.LEFT - TurnList.INDENT, SPDSettings.interfaceSize() > 0 ? 3 : status.top() + 42);
		add(list);

		CombatBorder border = new CombatBorder();
		border.camera = uiCamera;
		border.setRect(0, 0, uiCamera.width, uiCamera.height);
		add(border);
		overFogEffects.add(new TurnCircle());
		overFogEffects.add(new LockMark());
		add(new TargetView(status, inventory, menu));
		QuickKeys.clear();
		HoldKey.HEAL.forget();
		HoldKey.RANGED.forget();
		Ranged.forget();

		HealBox heal = new HealBox(status, inventory);
		heal.camera = uiCamera;
		add(heal);
		RangedBox ranged = new RangedBox(status, inventory);
		ranged.camera = uiCamera;
		add(ranged);

		AttackModeButton button = spdcoop$modeButton;
		KeyEvent.addKeyListener(spdcoop$keys = event -> {
			if (KeyBindings.getActionForKey(event) == SPDAction.TAG_ATTACK) Combat.held = event.pressed;
			if (event.code == Input.Keys.F6 && event.pressed && RealTime.active()) {
				Settings.nextAttackMode();
				button.refresh();
			}
			if (KeyBindings.getActionForKey(event) == Heal.ACTION && !GameScene.interfaceBlockingHero()) {
				HoldKey.HEAL.key(event.pressed);
				return true;
			}
			if (KeyBindings.getActionForKey(event) == Ranged.ACTION && !GameScene.interfaceBlockingHero()) {
				spdcoop$ranged(event.pressed);
				return true;
			}
			if (event.pressed && Ranged.aims() && Lock.target() != null) {
				Point way = spdcoop$way(KeyBindings.getActionForKey(event));
				if (way != null) {
					Lock.step(way.x, way.y);
					return true;
				}
			}
			if (Controls.modern && KeyBindings.getActionForKey(event) == SPDAction.TAG_ACTION && ActionIndicator.action != null && RealTime.active() && RealTime.replica == null
					&& !GameScene.showingWindow() && QuickKeys.key(QuickKeys.ABILITY, event.pressed)) return true;
			int slot = spdcoop$slotFor(KeyBindings.getActionForKey(event));
			return slot >= 0 && spdcoop$there(slot) && RealTime.active() && !GameScene.showingWindow() && QuickKeys.key(slot, event.pressed);
		});
	}

	/** While a throw is going on the key counts as it goes down, and then no more until it comes up. */
	@Unique private boolean spdcoop$thrown;

	@Unique
	private void spdcoop$ranged(boolean pressed) {
		if (pressed && spdcoop$thrown) return; // a held key may repeat
		if (pressed) spdcoop$thrown = !HoldKey.RANGED.down() && HeroControls.get().rangedAgain();
		if (!spdcoop$thrown) HoldKey.RANGED.key(pressed);
		if (!pressed) spdcoop$thrown = false;
	}

	/** Where a movement key points, or null for any other. */
	@Unique
	private static Point spdcoop$way(GameAction a) {
		if (a == SPDAction.N) return new Point(0, -1);
		if (a == SPDAction.NE) return new Point(1, -1);
		if (a == SPDAction.E) return new Point(1, 0);
		if (a == SPDAction.SE) return new Point(1, 1);
		if (a == SPDAction.S) return new Point(0, 1);
		if (a == SPDAction.SW) return new Point(-1, 1);
		if (a == SPDAction.W) return new Point(-1, 0);
		return a == SPDAction.NW ? new Point(-1, -1) : null;
	}

	@Inject(method = "destroy", at = @At("HEAD"))
	private void spdcoop$stop(CallbackInfo ci) {
		if (spdcoop$keys != null) KeyEvent.removeKeyListener(spdcoop$keys);
		spdcoop$keys = null;
		Combat.held = false;
	}
}
