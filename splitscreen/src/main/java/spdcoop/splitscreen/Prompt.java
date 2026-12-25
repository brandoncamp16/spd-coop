package spdcoop.splitscreen;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.noosa.NinePatch;
import com.watabou.noosa.ui.Component;

/** A small panel with a controller on it, over the first player's view, for whoever picks up another one. */
final class Prompt extends Component {
	private static final float SECONDS = 6;
	private static Prompt shown;
	private static String text;
	private static float left;

	private Prompt(String what) {
		camera = PixelScene.uiCamera;
		RenderedTextBlock t = PixelScene.renderTextBlock(7);
		t.setHightlighting(false);
		t.align(RenderedTextBlock.CENTER_ALIGN);
		t.text(what, Math.min(200, camera.width - 45));
		Image pad = Icons.CONTROLLER.get();
		NinePatch back = Chrome.get(Chrome.Type.GREY_BUTTON);
		back.size(pad.width() + t.width() + 16, Math.max(pad.height(), t.height()) + 10);
		back.x = PixelScene.align((camera.width - back.width()) / 2);
		back.y = PixelScene.align(camera.height * 0.2f);
		add(back);
		pad.x = back.x + 5;
		pad.y = back.y + (back.height() - pad.height()) / 2;
		PixelScene.align(pad);
		add(pad);
		add(t);
		t.setPos(pad.x + pad.width() + 6, back.y + (back.height() - t.height()) / 2);
		PixelScene.align(t);
	}

	/** Shows it for a while, instead of whatever is there. */
	static void show(String what) { show(what, SECONDS); }

	static void show(String what, float seconds) {
		if (!what.equals(text)) gone();
		text = what;
		left = seconds;
	}

	static void hide() {
		gone();
		text = null;
	}

	private static void gone() {
		if (shown != null) shown.killAndErase();
		shown = null;
	}

	/** Called on every frame. The screen may have been made anew since the last one. */
	static void frame() {
		if (text == null) return;
		if ((left -= Game.elapsed) <= 0) hide();
		else if (!Game.switchingScene() && Game.scene() instanceof PixelScene s && PixelScene.uiCamera != null && (shown == null || shown.parent != s)) s.addToFront(shown = new Prompt(text));
	}
}
