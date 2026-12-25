package spdcoop.base.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.NinePatch;
import com.watabou.noosa.PointerArea;
import com.watabou.noosa.ui.Component;

/** What to do in the practice room, at the top of the screen. */
public final class LessonBox extends Component {
	private static final int GAP = 4, SKIP = 26;

	private PointerArea cover;
	private NinePatch box;
	private RenderedTextBlock title, text;
	private RedButton skip;
	private String shown = "";

	@Override
	protected void createChildren() {
		add(cover = new PointerArea(0, 0, 0, 0)); // a click here is not meant for the dungeon
		add(box = Chrome.get(Chrome.Type.TOAST_TR));
		add(title = PixelScene.renderTextBlock(7));
		title.hardlight(Window.TITLE_COLOR);
		add(text = PixelScene.renderTextBlock(6));
		add(skip = new RedButton("Skip", 6) {
			@Override protected void onClick() { Practice.skip(); }
		});
	}

	@Override
	public void update() {
		super.update();
		Practice p = Practice.current();
		String words = p == null ? null : p.text();
		boolean there = words != null;
		box.visible = title.visible = text.visible = there;
		cover.active = there;
		skip.visible = skip.active = there && !p.praising();
		if (!there || (p.title() + words).equals(shown)) return;
		shown = p.title() + words;
		float room = PixelScene.uiCamera.width, wide = Math.min(170, room - 20);
		title.text(p.title());
		text.resetColor(); // before the words, which may have colours of their own
		text.text(words, (int) (wide - 2 * GAP));
		if (p.praising()) text.hardlight(0x44FF44);
		float height = 3 * GAP + Math.max(title.height(), 10) + text.height();
		// Smaller interfaces have the portrait and the menu at the top. On a wide screen it fits between them.
		boolean below = SPDSettings.interfaceSize() == 0 && (room - wide) / 2 < 95;
		setRect((int) ((room - wide) / 2), below ? 42 : 3, wide, height);
	}

	@Override
	protected void layout() {
		box.x = x;
		box.y = y;
		box.size(width, height);
		cover.x = x;
		cover.y = y;
		cover.width = width;
		cover.height = height;
		title.setPos(x + GAP, y + GAP);
		PixelScene.align(title);
		skip.setRect(right() - SKIP - 3, y + 3, SKIP, 11);
		text.setPos(x + GAP, y + 2 * GAP + Math.max(title.height(), 10));
		PixelScene.align(text);
	}
}
