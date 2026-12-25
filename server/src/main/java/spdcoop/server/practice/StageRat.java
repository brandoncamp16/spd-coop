package spdcoop.server.practice;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;

/** A rat that plays its part: it goes for one hero and hits them as hard as the scene needs. Everyone else it hardly hurts. */
public final class StageRat extends Rat {
	/** Enough for its share to be seen on the bar. */
	public static final int WORTH = 6;

	private final Char victim;
	private final int bite;

	/** For the game, which reads creatures from what the host sends this way. */
	public StageRat() { this(8, null, 1); }

	StageRat(int health, Char victim, int bite) {
		this.victim = victim;
		this.bite = bite;
		HP = HT = health;
		EXP = WORTH;
		maxLvl = 30;
		defenseSkill = 0;
		state = HUNTING;
	}

	@Override protected Char chooseEnemy() { return victim != null && victim.isAlive() ? victim : super.chooseEnemy(); }
	@Override public int attackSkill(Char target) { return target == victim && bite > 1 ? 1000 : super.attackSkill(target); }
	@Override public int damageRoll() { return enemy == victim ? bite : 1; }
	@Override public int drRoll() { return 0; }
}
