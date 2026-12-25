package spdcoop.base.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;

/** Something to practise on. It hardly hurts, is worth nothing, and if it is tame it only stands there. */
public final class TrainingRat extends Rat {
	private final boolean tame;

	/** For the game, which makes its creatures this way when it needs one to describe. */
	public TrainingRat() { this(8, true); }

	TrainingRat(int health, boolean tame) {
		this.tame = tame;
		HP = HT = health;
		EXP = 0;
		defenseSkill = 0;
		state = tame ? PASSIVE : WANDERING;
	}

	@Override
	protected boolean act() {
		if (tame) state = PASSIVE; // being hit wakes others up
		return super.act();
	}

	@Override public String name() { return "training rat"; }
	@Override public String description() { return "It is used to this."; }
	@Override public int damageRoll() { return 1; }
	@Override public int drRoll() { return 0; }
	@Override public int attackSkill(Char target) { return tame ? 0 : super.attackSkill(target); }
}
