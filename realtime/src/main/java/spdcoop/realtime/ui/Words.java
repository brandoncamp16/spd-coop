package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import java.util.HashMap;
import java.util.Map;

/** What texts that are looked at every frame need, without doing it all again every frame. */
final class Words {
	private static final int MOST = 200;
	private static final Map<String, String> titles = new HashMap<>();
	private static Languages language;

	private Words() {}

	/** The game's title case. That takes several patterns per word, so it is remembered. */
	static String title(String name) {
		if (language != Messages.lang() || titles.size() > MOST) titles.clear();
		language = Messages.lang();
		return titles.computeIfAbsent(name, Messages::titleCase);
	}

	/** Puts a text there, on whole pixels. All its words are only laid out again when it really moves. */
	static void place(RenderedTextBlock t, float left, float top) {
		float x = PixelScene.align(left), y = PixelScene.align(top);
		if (x != t.left() || y != t.top()) t.setPos(x, y);
	}
}
