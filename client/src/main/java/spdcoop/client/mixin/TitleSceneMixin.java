package spdcoop.client.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndVictoryCongrats;
import com.watabou.noosa.BitmapText;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Gizmo;
import com.watabou.utils.GameMath;
import com.watabou.utils.GameSettings;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.Mods;
import spdcoop.base.ui.UpdateCheck;
import spdcoop.client.ModsButton;
import spdcoop.client.NetGame;
import spdcoop.client.TitleButton;

/** Puts Multiplayer among the title screen's buttons, shows the mod's version and any updates under the game's own, and explains there why a network game ended. */
@Mixin(TitleScene.class)
abstract class TitleSceneMixin extends PixelScene {
	private static final int GREY = 0x9A9A9A, YELLOW = 0xFFFF44;
	/** From one line to the next. */
	private static final float LINE = 7;

	@Shadow private StyledButton btnPlay;
	@Shadow private StyledButton btnSupport;
	@Shadow private StyledButton btnRankings;
	@Shadow private StyledButton btnJournal;
	@Shadow private StyledButton btnNews;
	@Shadow private StyledButton btnChanges;
	@Shadow private StyledButton btnSettings;
	@Shadow private StyledButton btnAbout;
	@Shadow private BitmapText version;
	@Shadow private float uiAlpha;

	@Unique private TitleButton spdcoop$multiplayer;
	@Unique private final List<RenderedTextBlock> spdcoop$rows = new ArrayList<>();
	@Unique private ModsButton spdcoop$installed;
	@Unique private float spdcoop$versionX, spdcoop$versionY;

	@Inject(method = "create", at = @At("TAIL"))
	private void spdcoop$multiplayer(CallbackInfo ci) {
		TitleButton b = new TitleButton();
		if (landscape()) b.joinWide(btnPlay, btnSupport, btnRankings, btnJournal, btnSettings, btnNews, btnChanges, btnAbout);
		else b.joinTall(Camera.main.height - getCommonInsets().bottom - 14, btnPlay, btnSupport, btnRankings, btnJournal, btnNews, btnChanges, btnSettings, btnAbout);
		add(b);
		spdcoop$multiplayer = b;
		spdcoop$versionX = version.x;
		spdcoop$versionY = version.y;
		if (GameSettings.getBoolean("spdcoop_check_mod_updates", true)) UpdateCheck.daily();
		spdcoop$stack();
		String notice = NetGame.takeNotice();
		if (notice != null) addToFront(new WndMessage(notice));
		// The game's congratulations after a first win were there before the button, and belong over it.
		for (Gizmo g : new ArrayList<>(members)) if (g instanceof WndVictoryCongrats) bringToFront(g);
	}

	/** Under the game's version: our version, any mod with an update out, and how many mods are installed. */
	@Unique private void spdcoop$stack() {
		if (spdcoop$installed != null) spdcoop$installed.killAndErase();
		spdcoop$installed = null;
		for (RenderedTextBlock t : spdcoop$rows) t.killAndErase();
		spdcoop$rows.clear();
		version.visible = false; // it is written again in the size of the lines below it

		List<Mods.Entry> mods = Mods.installed();
		List<RenderedTextBlock> lines = new ArrayList<>();
		lines.add(spdcoop$line(version.text(), GREY));
		lines.add(spdcoop$line("Co-op v" + Mods.coopVersion(), GREY));
		for (Mods.Entry e : mods)
			if (UpdateCheck.out(e)) lines.add(spdcoop$line(e.name + " v" + UpdateCheck.latest(e) + " Is Out", YELLOW));

		float right = spdcoop$versionX + version.width();
		float top = spdcoop$versionY + version.height() - LINE;
		long off = mods.stream().filter(e -> !e.needs.isEmpty()).count();
		ModsButton count = new ModsButton((mods.size() == 1 ? "1 Mod Installed" : mods.size() + " Mods Installed") + (off > 0 ? ", " + off + " Off" : ""));
		count.setRect(right - count.textWidth() - ModsButton.AROUND, top - 1, count.textWidth() + 2 * ModsButton.AROUND, count.textHeight() + 1 + ModsButton.AROUND);
		add(count);
		spdcoop$installed = count;
		count.onChanged = this::spdcoop$stack;
		for (int i = lines.size() - 1; i >= 0; i--) {
			RenderedTextBlock t = lines.get(i);
			top -= LINE;
			t.setPos(right - t.width(), top);
			align(t);
			add(t);
			spdcoop$rows.add(t);
		}
	}

	@Unique private RenderedTextBlock spdcoop$line(String words, int color) {
		RenderedTextBlock t = renderTextBlock(words, 6);
		t.hardlight(color);
		return t;
	}

	/** The arrow at the bottom hides every button; these go with them. */
	@Inject(method = "updateFade", at = @At("TAIL"))
	private void spdcoop$fade(CallbackInfo ci) {
		float alpha = GameMath.gate(0f, uiAlpha, 1f);
		if (spdcoop$multiplayer != null) {
			spdcoop$multiplayer.enable(alpha != 0);
			spdcoop$multiplayer.alpha(alpha);
		}
		for (RenderedTextBlock t : spdcoop$rows) t.alpha(alpha);
		if (spdcoop$installed != null) {
			spdcoop$installed.enable(alpha != 0);
			spdcoop$installed.alpha(alpha);
		}
	}
}