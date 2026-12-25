package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import spdcoop.base.tutorial.Practice;
import spdcoop.realtime.Settings;
import spdcoop.server.ws.WsConnection;

/**
 * Between a run that was played alone and the same run as a hosted game, because somebody has picked up another controller.
 * The run is saved in its slot, and this player's own server goes on with it from there. If that fails, they go on alone.
 */
public final class TogetherScene extends PixelScene {
	private static int slot;
	private static Arrival arrival;
	private static boolean asked;

	/** Why nobody can join the run on the screen, "" if there is nothing to say about it, or null if somebody can. */
	public static String cannot() {
		if (!(Game.scene() instanceof GameScene) || Game.switchingScene() || Practice.on() || Dungeon.hero == null || !Dungeon.hero.isAlive()) return "";
		if (Dungeon.daily || Dungeon.dailyReplay) return "Nobody can join the daily run.";
		if (Dungeon.challenges != 0) return "Nobody can join a run with challenges.";
		return GamesInProgress.curSlot < 1 || GamesInProgress.curSlot > GamesInProgress.MAX_SLOTS ? "" : null;
	}

	/** Saves the run and starts the server. Between two frames only. */
	public static void begin() throws IOException {
		slot = GamesInProgress.curSlot;
		Game.scene().onPause(); // which saves everything
		Path folder = folder(slot);
		backup(folder);
		Settings.chooseDifficulty(Settings.difficulty());
		asked = false;
		String name = WndMultiplayer.name();
		arrival = new Arrival(() -> {
			int port = HostProcess.start(folder, folder.resolveSibling("coop-" + folder.getFileName() + ".dat"), name);
			LocalPlayers.mod.hosting(port);
			return WsConnection.connect("127.0.0.1", port, 10_000);
		}, name, "", Dungeon.hero.heroClass, List.of());
		Game.switchScene(TogetherScene.class);
	}

	private static Path folder(int slot) { return FileUtils.getFileHandle(GamesInProgress.gameFolder(slot)).file().toPath().toAbsolutePath(); }

	/** The run as it was before others joined, in case anything goes wrong with it. Only the last time is kept. */
	private static void backup(Path folder) throws IOException {
		Path to = folder.resolveSibling("before-coop").resolve(folder.getFileName());
		Files.createDirectories(to);
		for (Path old : files(to)) Files.delete(old);
		for (Path p : files(folder)) Files.copy(p, to.resolve(p.getFileName()));
	}

	private static List<Path> files(Path folder) throws IOException {
		try (Stream<Path> all = Files.list(folder)) {
			return all.filter(Files::isRegularFile).toList();
		}
	}

	@Override
	public void create() {
		super.create();
		int w = Camera.main.width, h = Camera.main.height;
		RenderedTextBlock text = renderTextBlock("Player " + LocalPlayers.mod.newest() + " is joining...", 9);
		text.setPos((w - text.width()) / 2, h / 2f - text.height() - 6);
		align(text);
		add(text);
		RedButton cancel = new RedButton("Cancel") {
			@Override protected void onClick() {
				arrival.giveUp();
				back(null);
			}
		};
		cancel.setRect((w - 80) / 2f, h / 2f + 6, 80, 18);
		add(cancel);
		fadeIn();
	}

	@Override
	public void update() {
		super.update();
		if (Game.switchingScene()) return;
		if (arrival.update()) {
			if (arrival.problem() != null) back(arrival.problem());
		} else if (arrival.party() != null && !asked) {
			asked = true;
			LocalPlayers.mod.joined();
			arrival.start();
		}
	}

	/** Goes on alone. */
	private static void back(String why) {
		GamesInProgress.curSlot = slot;
		InterlevelScene.mode = InterlevelScene.Mode.CONTINUE;
		Game.switchScene(InterlevelScene.class);
		if (why != null) LocalPlayers.mod.say(why);
	}

	@Override
	protected void onBackPressed() {
		arrival.giveUp();
		back(null);
	}
}
