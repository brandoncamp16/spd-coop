package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import java.io.IOException;
import spdcoop.net.Messages;
import spdcoop.server.Saves;

/**
 * Puts a run that was won together among this player's own: a place in the rankings, and the badges for winning.
 * What the party did counts for everyone, with each player's own hero, level and things. All else that happens
 * in a network game leaves the player's badges and journal alone; see {@code ProgressMixin}.
 */
public final class WonRun {
	private static final String HERO = "hero";
	/** This one thing may be written although a network game is on. */
	private static boolean writing;

	private WonRun() {}

	public static boolean writing() { return writing; }

	/** Works on a copy of the hero: the original takes their effects away for this, and the window still shows them. */
	public static void record(Messages.Ended how) {
		Hero shown = Dungeon.hero;
		try {
			Bundle b = new Bundle();
			b.put(HERO, shown);
			b = Saves.read(Saves.bytes(b));
			Statistics.restoreFromBundle(Saves.read(how.stats()));
			// The badges of this session, some of which this window made up, make way for the player's own.
			Badges.unload();
			Badges.reset();
			Dungeon.hero = (Hero) b.get(HERO);
			Badges.validateVictory();
			if (how.surface()) Badges.validateHappyEnd();
			Dungeon.win(Amulet.class);
			writing = true;
			Badges.saveGlobal(true);
		} catch (IOException | RuntimeException e) {
			Game.reportException(e); // the party has won all the same
		} finally {
			writing = false;
			Dungeon.hero = shown;
		}
	}
}
