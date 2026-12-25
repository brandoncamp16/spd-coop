package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.effects.BlobEmitter;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.watabou.noosa.Group;
import spdcoop.realtime.ui.TurnList;

/** The dungeon screen's creature and gas layers, handed over by a mixin while the screen exists. */
public final class GameSceneParts {
	private static Group mobs, gases;

	private GameSceneParts() {}

	public static void layers(Group creatures, Group clouds) {
		mobs = creatures;
		gases = clouds;
		if (creatures != null) return;
		TurnList.names = c -> null;
		TurnList.below = () -> 0f;
	}
	/** Friends go to the top left, below the player's own pane if that is there too. */
	public static void addPortraits(Group scene, StatusPane status) {
		PartyPortraits p = new PartyPortraits();
		p.camera = PixelScene.uiCamera;
		p.setPos(status.left() + 6, SPDSettings.interfaceSize() > 0 ? 6 : status.top() + 42);
		scene.add(p);
		LocalPlayers.mod.dungeon(scene);
		TurnList.names = NetGame::nameOf;
		TurnList.below = () -> p.bottom() + 4;
	}

	static boolean showing() { return mobs != null; }

	/** Gives fire and gas that began after the screen was made something to be seen by. */
	static void showGas(Iterable<Blob> all) {
		if (gases == null) return;
		for (Blob b : all) if (b.emitter == null) gases.add(new BlobEmitter(b));
	}

	static void addMobSprite(CharSprite s) {
		if (mobs == null) return;
		mobs.add(s);
		GameScene.sortMobSprites();
	}
}
