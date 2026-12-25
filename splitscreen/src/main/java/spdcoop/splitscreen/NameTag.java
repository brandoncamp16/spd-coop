package spdcoop.splitscreen;

import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.MenuPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.ui.Component;
import spdcoop.client.WndMultiplayer;

/** Whose part of the window this is, at its upper right, while several play on this computer. */
public final class NameTag extends Component {
	/** Room for the floor's number and the challenges beside the game's menu. */
	private static final float BESIDE = MenuPane.WIDTH + 18, ABOVE = 2;
	private RenderedTextBlock text;
	private String shown = "";

	@Override
	protected void createChildren() {
		add(text = PixelScene.renderTextBlock(7));
		text.setHightlighting(false);
	}

	@Override
	public void update() {
		super.update();
		String now = Splitscreen.guest() ? Guest.name() : Splitscreen.several() ? WndMultiplayer.name() : "";
		if (now.equals(shown)) return;
		shown = now;
		text.text(Messages.capitalize(now));
		text.setPos(camera().width - BESIDE - text.width(), ABOVE);
		PixelScene.align(text);
	}
}
