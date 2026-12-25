package spdcoop.base.ui;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;

/** The "N Mods Installed" line on the title screen: plain text that opens the Mods window. */
public final class ModsButton extends Button {
	/** Room beside and below the words that can be pressed too: they are small. */
	public static final float AROUND = 4;

	private final RenderedTextBlock text;
	private int seen = UpdateCheck.changed();

	/** Called when a background check finishes, so the title screen can lay itself out again. */
	public Runnable onChanged;

	public ModsButton(String words) {
		text = PixelScene.renderTextBlock(words, 6);
		text.hardlight(0xE0E0D8);
		add(text);
	}

	public float textWidth() { return text.width(); }

	public float textHeight() { return text.height(); }

	@Override
	protected void layout() {
		super.layout();
		text.setPos(x + AROUND, y + 1);
		PixelScene.align(text);
	}

	@Override
	public void update() {
		super.update();
		if (onChanged != null && UpdateCheck.changed() != seen) {
			seen = UpdateCheck.changed();
			onChanged.run();
		}
	}

	@Override
	protected void onClick() { ShatteredPixelDungeon.scene().addToFront(new WndMods()); }

	public void enable(boolean enabled) {
		visible = active = enabled;
	}

	public void alpha(float a) {
		text.alpha(a);
	}
}