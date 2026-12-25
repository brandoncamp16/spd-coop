package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.input.ControllerHandler;
import com.watabou.input.GameAction;
import com.watabou.input.PointerEvent;
import com.watabou.utils.Point;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.realtime.HeldWay;
import spdcoop.realtime.Lock;
import spdcoop.realtime.NextInput;
import spdcoop.realtime.QuickKeys;
import spdcoop.realtime.Ranged;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.Shots;
import spdcoop.realtime.logic.KeyTaps;

/** A click on an enemy in mid-step picks the enemy, not the cell it is leaving. Clicks and keys during a turn say what comes next. */
@Mixin(CellSelector.class)
abstract class CellSelectorMixin {
	@Shadow public CellSelector.Listener listener;
	@Shadow private GameAction heldAction1;
	@Shadow private GameAction heldAction2;
	@Shadow private GameAction heldAction3;
	@Shadow private GameAction leftStickAction;
	@Shadow private Point directionFromAction(GameAction action) { throw new AssertionError(); }

	@Shadow private int lastCellMoved;

	@Unique private final KeyTaps spdcoop$taps = new KeyTaps();
	/** Which way each of the held keys goes, in {@link #spdcoop$watchKeys}. */
	@Unique private final int[] spdcoop$x = new int[4], spdcoop$y = new int[4];
	@Unique private final HeldWay spdcoop$way = new HeldWay();

	@ModifyVariable(method = "select(II)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int spdcoop$follow(int cell) { return Shots.follow(cell); }

	/** The original only stops what the hero was doing, and forgets the click. */
	@Inject(method = "select(II)V", at = @At("HEAD"), cancellable = true)
	private void spdcoop$next(int cell, int button, CallbackInfo ci) {
		if (button != PointerEvent.RIGHT && cell >= 0 && Dungeon.hero.ready) Ranged.shot(Shots.follow(cell));
		if (button == PointerEvent.RIGHT || cell < 0 || !NextInput.applies() || Dungeon.hero.ready || spdcoop$elsewhere()) return;
		NextInput.click(Shots.follow(cell));
		ci.cancel();
	}

	/** Whether clicks and keys are not about where the hero goes: a window is open, or an item asks for a cell. */
	@Unique
	private boolean spdcoop$elsewhere() { return listener == null || listener.prompt() != null || GameScene.interfaceBlockingHero(); }

	/** The original looks at the movement keys only while the hero is free, so a short tap during a step was lost. */
	@Inject(method = "update", at = @At("HEAD"))
	private void spdcoop$watchKeys(CallbackInfo ci) {
		if (Dungeon.hero == null || Dungeon.level == null || spdcoop$elsewhere()) {
			spdcoop$taps.clear();
			return;
		}
		spdcoop$held(0, heldAction1);
		spdcoop$held(1, heldAction2);
		spdcoop$held(2, heldAction3);
		spdcoop$held(3, leftStickAction);
		boolean pressed = spdcoop$taps.update(spdcoop$x, spdcoop$y);
		if (NextInput.applies()) {
			if (pressed && NextInput.busy(Dungeon.hero)) NextInput.click(spdcoop$cell());
		} else if (RealTime.replica != null && spdcoop$taps.missed()) {
			Dungeon.hero.handle(spdcoop$cell()); // goes to the host
		}
	}

	@Unique
	private void spdcoop$held(int i, GameAction key) {
		Point way = key == null || key == SPDAction.NONE ? null : directionFromAction(key);
		spdcoop$x[i] = way == null ? 0 : way.x;
		spdcoop$y[i] = way == null ? 0 : way.y;
	}

	@Unique
	private int spdcoop$cell() { return Dungeon.hero.pos + spdcoop$taps.x() + spdcoop$taps.y() * Dungeon.level.width(); }

	/** While an enemy is locked on, the stick and the keys pick another one. In the original they call the shot off. */
	@Inject(method = "moveFromActions", at = @At("HEAD"), cancellable = true)
	private void spdcoop$holdStill(GameAction[] actions, CallbackInfoReturnable<Boolean> cir) {
		if ((Ranged.aims() || ControllerHandler.controllerActive) && Lock.target() != null) cir.setReturnValue(false);
	}

	@Inject(method = "moveFromActions", at = @At("RETURN"))
	private void spdcoop$served(GameAction[] actions, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) return;
		spdcoop$taps.served();
		spdcoop$way.ordered(lastCellMoved);
	}

	/** A held key goes on to the next enemy, or into the cell if it is free now. */
	@Inject(method = "processKeyHold", at = @At("HEAD"))
	private void spdcoop$goOn(CallbackInfo ci) {
		if (RealTime.active() && lastCellMoved >= 0 && spdcoop$way.changed(lastCellMoved)) lastCellMoved = -1;
	}

	/** A quickslot key goes before a movement key that is still held. */
	@Inject(method = "processKeyHold", at = @At("HEAD"), cancellable = true)
	private void spdcoop$quickslotFirst(CallbackInfo ci) { if (QuickKeys.waiting()) ci.cancel(); }
}
