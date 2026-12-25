package spdcoop.base.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.Game;

/** One room with water at two sides and stairs that lead back to the title screen. */
public final class PracticeLevel extends Level {
	private static final int WIDTH = 17, HEIGHT = 13;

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
		int stairs = WIDTH / 2 + (HEIGHT - 3) * WIDTH;
		map[stairs] = Terrain.ENTRANCE;
		transitions.add(new LevelTransition(this, stairs, LevelTransition.Type.REGULAR_ENTRANCE));
		return true;
	}

	@Override
	public boolean activateTransition(Hero hero, LevelTransition way) {
		Game.runOnRenderThread(() -> GameScene.show(new WndOptions("Leave The Tutorial?", "The stairs lead back to the title screen.", "Leave", "Stay") {
			@Override protected void onSelect(int index) { if (index == 0) Practice.leave(); }
		}));
		return false;
	}

	@Override public Mob createMob() { return null; }
	@Override protected void createMobs() {}
	@Override protected void createItems() { itemsToSpawn.clear(); }
	@Override public Actor addRespawner() { return null; }
	@Override public int randomRespawnCell(Char ch) { return entrance() - width(); }
}
