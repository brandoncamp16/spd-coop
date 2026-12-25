package spdcoop.client.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndVictoryCongrats;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Gizmo;
import com.watabou.utils.GameMath;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.client.NetGame;
import spdcoop.client.TitleButton;

/** Puts Multiplayer among the title screen's buttons, and explains there why a network game ended. */
@Mixin(TitleScene.class)
abstract class TitleSceneMixin extends PixelScene {
	@Shadow private StyledButton btnPlay;
	@Shadow private StyledButton btnSupport;
	@Shadow private StyledButton btnRankings;
	@Shadow private StyledButton btnJournal;
	@Shadow private StyledButton btnNews;
	@Shadow private StyledButton btnChanges;
	@Shadow private StyledButton btnSettings;
	@Shadow private StyledButton btnAbout;
	@Shadow private float uiAlpha;

	@Unique private TitleButton spdcoop$multiplayer;

	@Inject(method = "create", at = @At("TAIL"))
	private void spdcoop$multiplayer(CallbackInfo ci) {
		TitleButton b = new TitleButton();
		if (landscape()) b.joinWide(btnPlay, btnSupport, btnRankings, btnJournal, btnSettings, btnNews, btnChanges, btnAbout);
		else b.joinTall(Camera.main.height - getCommonInsets().bottom - 14, btnPlay, btnSupport, btnRankings, btnJournal, btnNews, btnChanges, btnSettings, btnAbout);
		add(b);
		spdcoop$multiplayer = b;
		String notice = NetGame.takeNotice();
		if (notice != null) addToFront(new WndMessage(notice));
		// The game's congratulations after a first win were there before the button, and belong over it.
		for (Gizmo g : new ArrayList<>(members)) if (g instanceof WndVictoryCongrats) bringToFront(g);
	}

	/** The arrow at the bottom hides every button; these go with them. */
	@Inject(method = "updateFade", at = @At("TAIL"))
	private void spdcoop$fade(CallbackInfo ci) {
		float alpha = GameMath.gate(0f, uiAlpha, 1f);
		if (spdcoop$multiplayer != null) {
			spdcoop$multiplayer.enable(alpha != 0);
			spdcoop$multiplayer.alpha(alpha);
		}
	}
}