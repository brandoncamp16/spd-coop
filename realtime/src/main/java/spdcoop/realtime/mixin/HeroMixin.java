package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.realtime.Acts;
import spdcoop.realtime.Beats;
import spdcoop.realtime.Combat;
import spdcoop.realtime.HeroInput;
import spdcoop.realtime.Pace;
import spdcoop.realtime.PickUp;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtActor;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.Stairs;
import spdcoop.realtime.Veins;
import spdcoop.realtime.logic.AttackGate;
import spdcoop.realtime.logic.Beat;
import spdcoop.realtime.logic.Glance;
import spdcoop.realtime.logic.PressBuffer;
import spdcoop.realtime.logic.RestRegen;
import spdcoop.realtime.logic.TurnMeter;

@Mixin(Hero.class)
public abstract class HeroMixin implements RtHero {
	@Shadow private boolean actAttack(HeroAction.Attack action) { throw new AssertionError(); }
	@Shadow private void ready() { throw new AssertionError(); }

	@Unique private AttackGate spdcoop$weapon = new AttackGate();
	@Unique private final PressBuffer spdcoop$presses = new PressBuffer(0.25f);
	@Unique private RestRegen spdcoop$rest = new RestRegen(2f, 3f);
	@Unique private HeroInput spdcoop$input;
	@Unique private float spdcoop$bodyUntil;
	@Unique private TurnMeter spdcoop$turn = new TurnMeter();
	@Unique private int spdcoop$tapped = -1;
	@Unique private int spdcoop$current = -1;
	@Unique private int spdcoop$lastPos = -1;
	@Unique private float spdcoop$refreshAt;
	@Unique private Glance spdcoop$glance = new Glance();
	@Unique private float spdcoop$turns;
	@Unique private boolean spdcoop$waiting;
	@Unique private int spdcoop$stepFrom = -1;
	@Unique private boolean spdcoop$stepping;
	/** Rule time until which a step is waiting for the last swing. */
	@Unique private float spdcoop$heldUntil;
	@Unique private HeroAction spdcoop$asked;

	@Override public AttackGate spdcoop$weapon() { return spdcoop$weapon; }
	@Unique private final Beat spdcoop$beat = new Beat();
	@Unique private float spdcoop$waitsFor;
	@Unique private float spdcoop$freeAt;
	@Unique private float spdcoop$before;

	@Override public float spdcoop$bodyUntil() { return spdcoop$bodyUntil; }
	@Override public void spdcoop$busyUntil(float real) { spdcoop$bodyUntil = Math.max(spdcoop$bodyUntil, real); }
	@Override public Beat spdcoop$beat() { return spdcoop$beat; }
	@Override public float spdcoop$waitsFor() { return spdcoop$waitsFor; }
	@Override public void spdcoop$waitsFor(float w) { spdcoop$waitsFor = w; }
	@Override public float spdcoop$freeAt() { return spdcoop$freeAt; }
	@Override public void spdcoop$freeAt(float w) { spdcoop$freeAt = w; }
	@Override public void spdcoop$asked(HeroAction action) { spdcoop$asked = action; }
	@Override public TurnMeter spdcoop$turn() { return spdcoop$turn; }
	@Override public PressBuffer spdcoop$presses() { return spdcoop$presses; }
	@Override public RestRegen spdcoop$rest() { return spdcoop$rest; }
	@Override public HeroInput spdcoop$input() { return spdcoop$input; }
	@Override public void spdcoop$input(HeroInput input) { spdcoop$input = input; }
	@Unique private boolean spdcoop$afk;
	/** Counted among what makes them invisible. A window that only shows this hero does not count. */
	@Unique private boolean spdcoop$hidden;
	@Override public boolean spdcoop$afk() { return spdcoop$afk; }

	@Override
	public void spdcoop$afk(boolean away) {
		spdcoop$afk = away;
		boolean hide = away && RealTime.inRoom();
		if (hide != spdcoop$hidden) ((Hero) (Object) this).invisible += hide ? 1 : -1;
		spdcoop$hidden = hide;
	}

	@Inject(method = "damage", at = @At("HEAD"), cancellable = true)
	private void spdcoop$unhurt(int dmg, Object src, CallbackInfo ci) { if (spdcoop$afk) ci.cancel(); }

	@Override public int spdcoop$tapped() { return spdcoop$tapped; }
	@Override public void spdcoop$tapped(int id) { spdcoop$tapped = id; }
	@Override public int spdcoop$current() { return spdcoop$current; }
	@Override public void spdcoop$current(int id) { spdcoop$current = id; }
	@Override public int spdcoop$lastPos() { return spdcoop$lastPos; }
	@Override public void spdcoop$lastPos(int pos) { spdcoop$lastPos = pos; }
	@Override public float spdcoop$refreshAt() { return spdcoop$refreshAt; }
	@Override public void spdcoop$refreshAt(float w) { spdcoop$refreshAt = w; }
	@Override public Glance spdcoop$glance() { return spdcoop$glance; }
	@Override public float spdcoop$turns() { return spdcoop$turns; }
	@Override public void spdcoop$turns(float t) { spdcoop$turns = t; }
	@Override public boolean spdcoop$swing(HeroAction.Attack action) { return actAttack(action); }

	@Override
	public void spdcoop$resetClocks() {
		spdcoop$weapon = new AttackGate();
		spdcoop$rest = new RestRegen(2f, 3f);
		spdcoop$presses.clear();
		spdcoop$bodyUntil = 0;
		spdcoop$waitsFor = 0;
		spdcoop$freeAt = 0;
		spdcoop$turn = new TurnMeter();
		spdcoop$heldUntil = 0;
		spdcoop$refreshAt = 0;
		spdcoop$glance = new Glance();
		spdcoop$current = -1;
		spdcoop$lastPos = -1; // the first rest check then counts as a move, so no healing is back-dated
	}

	/** Anything that takes the hero's time also keeps the body busy, even while time is frozen. */
	@Inject(method = "spendConstant", at = @At("HEAD"))
	private void spdcoop$busy(float time, CallbackInfo ci) {
		spdcoop$before = ((RtActor) this).spdcoop$rtTime();
		spdcoop$count(time);
	}

	@Inject(method = "spendConstant", at = @At("RETURN"))
	private void spdcoop$spent(float time, CallbackInfo ci) {
		if (!RealTime.active() || time <= 0) return;
		Beats.spent((Hero) (Object) this, spdcoop$before, time);
		if (!spdcoop$stepping) Acts.spent((Hero) (Object) this, spdcoop$waiting);
	}

	/** Hunger is paid for doing things. Standing still, resting and being paralysed are free. */
	@Unique
	private void spdcoop$count(float turns) {
		Hero self = (Hero) (Object) this;
		if (!RealTime.active() || turns <= 0 || spdcoop$waiting || self.resting || self.paralysed > 0 || RealTime.freezesTime(self)) return;
		spdcoop$turns += turns;
	}

	@Inject(method = "rest", at = @At("HEAD"))
	private void spdcoop$wait(boolean fully, CallbackInfo ci) { spdcoop$waiting = true; }

	@Inject(method = "rest", at = @At("RETURN"))
	private void spdcoop$waited(boolean fully, CallbackInfo ci) { spdcoop$waiting = false; }

	@ModifyArg(method = "getCloser", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Hero;spend(F)V"))
	private float spdcoop$walk(float time) {
		return RealTime.active() ? spdcoop$quicker(time) : time;
	}

	/** A step can be quicker here than in the original, but is as much work. */
	@Unique
	private float spdcoop$quicker(float time) {
		float quick = time * Pace.heroStep((Hero) (Object) this);
		spdcoop$count(time - quick);
		return quick;
	}

	/** In a fight a step waits for the last swing to finish, the way a turn would. */
	@Inject(method = "getCloser", at = @At("HEAD"), cancellable = true)
	private void spdcoop$finishSwing(int target, CallbackInfoReturnable<Boolean> cir) {
		Hero self = (Hero) (Object) this;
		spdcoop$stepFrom = self.pos;
		spdcoop$stepping = true;
		if (!RealTime.active() || target == self.pos || self.rooted) return;
		float left = spdcoop$weapon.readyAt() - RealTime.world();
		if (left <= 0 || !Pace.fighting(self)) return;
		if (Beats.keeps(self)) {
			Beats.hold(self, spdcoop$weapon.readyAt());
		} else {
			spdcoop$waiting = true; // waiting is not work, so it costs no food
			self.spendConstant(left);
			spdcoop$waiting = false;
		}
		spdcoop$heldUntil = RealTime.world() + left;
		spdcoop$stepping = false;
		cir.setReturnValue(true); // the step is still wanted, and is tried again after the wait
	}

	/** A click on the floor is a new wish: an item that was being aimed is not used after all. */
	@Inject(method = "handle", at = @At("HEAD"))
	private void spdcoop$otherWish(int cell, CallbackInfoReturnable<Boolean> cir) {
		Acts.forget((Hero) (Object) this);
		Veins.wanted((Hero) (Object) this, cell);
	}

	/** What the player asked for begins now, and from here on goes by the usual rules. */
	@Inject(method = "act", at = @At("HEAD"))
	private void spdcoop$begins(CallbackInfoReturnable<Boolean> cir) { spdcoop$asked = null; }

	/** Being hit during the turn before, or while waiting for the beat or for the last swing, must not cancel the step: that is when it is needed most. */
	@Inject(method = "interrupt", at = @At("HEAD"), cancellable = true)
	private void spdcoop$keepStep(CallbackInfo ci) {
		Hero self = (Hero) (Object) this;
		if (RealTime.active() && self.curAction != null && (self.curAction == spdcoop$asked || Beats.waits(self) || RealTime.world() <= spdcoop$heldUntil + 2 * RealTime.DT)) ci.cancel();
	}

	/** Every step ends the fight, unless it was a step towards the enemy, and picks up what is there. */
	@Inject(method = "getCloser", at = @At("RETURN"))
	private void spdcoop$stepped(int target, CallbackInfoReturnable<Boolean> cir) {
		spdcoop$stepping = false;
		if (!RealTime.active() || !cir.getReturnValueZ() || ((Hero) (Object) this).pos == spdcoop$stepFrom) return;
		spdcoop$current = spdcoop$tapped = -1;
		spdcoop$presses.clear();
		Acts.stepped((Hero) (Object) this);
		PickUp.sweep((Hero) (Object) this);
		Stairs.stepped((Hero) (Object) this);
	}

	/** The hero can walk on at once after a search. It still makes them as hungry as before. */
	@ModifyArg(method = "search", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Hero;spendAndNext(F)V"))
	private float spdcoop$search(float time) {
		if (!RealTime.active()) return time;
		spdcoop$count(time);
		return 0;
	}

	@ModifyArg(method = "actMove", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Hero;spendAndNext(F)V"))
	private float spdcoop$trample(float time) {
		return RealTime.active() ? spdcoop$quicker(time) : time;
	}

	/** A click on an enemy in reach: honour the attack mode and the weapon's cooldown. */
	@Inject(method = "actAttack", at = @At("HEAD"), cancellable = true)
	private void spdcoop$click(HeroAction.Attack action, CallbackInfoReturnable<Boolean> cir) {
		if (!RealTime.active() || Combat.swinging() || action.target == null) return;
		Hero self = (Hero) (Object) this;
		Char target = action.target;
		spdcoop$tapped = target.id();
		if (!(target.isAlive() && self.canAttack(target) && target.invisible == 0)) return; // walk up to it
		spdcoop$current = target.id();
		float now = RealTime.world();
		if (!spdcoop$weapon.ready(now)) {
			spdcoop$presses.press(now, target.id());
			ready();
			cir.setReturnValue(false);
		}
	}

	@Redirect(method = "actAttack", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/sprites/CharSprite;attack(I)V"))
	private void spdcoop$swingSprite(CharSprite sprite, int cell) {
		Combat.swingSprite(sprite, cell, (Hero) (Object) this);
	}

	/** The swing's delay starts the weapon cooldown instead of taking the hero's turn. */
	@Redirect(method = "onAttackComplete", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Hero;spend(F)V"))
	private void spdcoop$weaponDelay(Hero self, float delay) {
		if (!RealTime.active()) {
			self.spend(delay);
			return;
		}
		spdcoop$count(delay);
		Beats.swung(self, delay);
	}

	/** Taking damage does not stop a held movement key in real time. */
	@Redirect(method = "interrupt", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/scenes/GameScene;resetKeyHold()V"))
	private void spdcoop$keepKeyHold() {
		if (!RealTime.active()) com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.resetKeyHold();
	}
}
