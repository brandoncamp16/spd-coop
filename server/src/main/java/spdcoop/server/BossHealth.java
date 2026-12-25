package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DwarfKing;
import com.watabou.utils.Random;
import spdcoop.realtime.RtHero;
import spdcoop.server.headless.Stage;

/**
 * Lets the five bosses last longer against a party, if the game's rules say so: as if they had half as much
 * health again for each hero past the first. The number itself stays, and each blow counts for less.
 * Their fights change at certain numbers, some of them fixed, and this way none of that shifts.
 */
public final class BossHealth {
	private static final int MOST = 5;
	private static final float STEP = 0.5f;

	private BossHealth() {}

	/** How many times its usual health a boss is worth against so many. */
	public static float times(int heroes) { return 1 + STEP * (Math.max(1, Math.min(MOST, heroes)) - 1); }

	/** What a blow of {@code damage} takes off. A part left over is a chance of one more. */
	public static int damage(Char who, int damage, Object by) {
		if (damage <= 0 || !Rules.now().bosses() || Stage.party == null || !Dungeon.bossLevel() || who.alignment != Char.Alignment.ENEMY
				|| !Char.hasProp(who, Char.Property.BOSS)) return damage;
		// How many of his servants have to fall is part of the king's fight, and not a blow.
		if (by instanceof DwarfKing.KingDamager) return damage;
		int up = 0;
		for (Hero h : Stage.party.get()) if (h.isAlive() && !((RtHero) h).spdcoop$afk()) up++;
		float less = damage / times(up);
		int sure = (int) less;
		return less > sure && Random.Float() < less - sure ? sure + 1 : sure;
	}
}
