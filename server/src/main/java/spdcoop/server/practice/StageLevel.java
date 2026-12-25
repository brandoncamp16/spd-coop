package spdcoop.server.practice;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;

/** The one room where the bots show how to play together. There is no way out but the menu. */
public final class StageLevel extends Level {
	private static final int WIDTH = 17, HEIGHT = 13;

	/** This process is only for the tutorial, and this room is its whole dungeon. */
	public static boolean only;

	{
		color1 = 0x48763c;
		color2 = 0x59994a;
	}

	@Override public String tilesTex() { return Assets.Environment.TILES_SEWERS; }
	@Override public String waterTex() { return Assets.Environment.WATER_SEWERS; }

	@Override
	protected boolean build() {
		setSize(WIDTH, HEIGHT);
		for (int y = 2; y < HEIGHT - 2; y++) for (int x = 2; x < WIDTH - 2; x++) {
			boolean corner = Math.min(x - 2, WIDTH - 3 - x) + Math.min(y - 2, HEIGHT - 3 - y) < 3;
			map[x + y * WIDTH] = corner ? Terrain.WATER : (x * 7 + y * 5) % 11 == 0 ? Terrain.EMPTY_DECO : Terrain.EMPTY;
		}
		// Where everybody arrives. It looks like the rest of the floor, as it leads nowhere.
		transitions.add(new LevelTransition(this, WIDTH / 2 + HEIGHT / 2 * WIDTH, LevelTransition.Type.REGULAR_ENTRANCE));
		return true;
	}

	@Override public boolean activateTransition(Hero hero, LevelTransition way) { return false; }
	@Override public Mob createMob() { return null; }
	@Override protected void createMobs() {}
	@Override protected void createItems() { itemsToSpawn.clear(); }
	@Override public Actor addRespawner() { return null; }
	@Override public int randomRespawnCell(Char ch) { return entrance(); }
}
