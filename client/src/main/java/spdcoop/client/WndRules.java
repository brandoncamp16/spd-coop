package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.utils.GameSettings;
import java.util.function.Function;
import java.util.function.Predicate;
import spdcoop.base.ui.Choice;
import spdcoop.base.ui.Rows;
import spdcoop.server.Rules;

/** The rules of playing together, for the next game this player hosts. */
final class WndRules extends Window {
	private static final String KEY = "spdcoop_rules";
	private static final int ROW = 16, GAP = 2, GREY = 0xB0B0A4;

	private final int wide = Rows.window();
	private final Runnable closed;
	private float y;

	/** {@code closed} hears that it is, as the rules may be others now. */
	WndRules(Runnable closed) {
		this.closed = closed;
		RenderedTextBlock title = PixelScene.renderTextBlock("Rules Of Your Game", 9);
		title.hardlight(TITLE_COLOR);
		title.setPos((wide - title.width()) / 2, GAP);
		PixelScene.align(title);
		add(title);
		y = title.bottom() + 2 * GAP;
		row("Enemies", "How soon enemies come back once two heroes play: within seconds, or after 50 turns as when alone.",
				"Back Soon", "Back Late", r -> !r.fast(), second -> with(!second, null, null, null, null));
		row("Rewards", "What the Ghost, the Wandmaker and the Imp give. Alone and usually, the Ghost has one reward and the Wandmaker two.",
				"Usual", "Each Hero", Rules::rewards, second -> with(null, second, null, null, null));
		row("Masks", "The mask of the Tengu and the crown of the Dwarf King: one for all, or one for each hero.",
				"One", "Each Hero", Rules::masks, second -> with(null, null, second, null, null));
		row("Bosses", "As tough as alone, or half as tough again for each hero past the first.",
				"Usual", "Party Size", Rules::bosses, second -> with(null, null, null, second, null));
		row("Dungeon", "In a public dungeon items, chests and bosses come back, and who is lost for good starts anew.",
				"One Run", "Public", Rules::open, second -> with(null, null, null, null, second));
		resize(wide, (int) Math.ceil(y));
	}

	@Override public void hide() {
		super.hide();
		closed.run();
	}

	private void row(String name, String words, String first, String second, Predicate<Rules> is, Function<Boolean, Rules> with) {
		Choice c = new Choice(6, name, () -> is.test(chosen()) ? 1 : 0, i -> GameSettings.put(KEY, with.apply(i == 1).toString()), first, second);
		float high = c.wanted(ROW);
		c.setRect(0, y, wide, high);
		add(c);
		RenderedTextBlock t = PixelScene.renderTextBlock(5);
		t.hardlight(GREY);
		t.text(words, wide - 2 * GAP);
		t.setPos(GAP, c.bottom() + GAP);
		PixelScene.align(t);
		add(t);
		y = t.bottom() + 2 * GAP;
	}

	/** The chosen rules with some of them changed; null leaves one as it is. */
	private static Rules with(Boolean fast, Boolean rewards, Boolean masks, Boolean bosses, Boolean open) {
		Rules r = chosen();
		return new Rules(fast == null ? r.fast() : fast, rewards == null ? r.rewards() : rewards, masks == null ? r.masks() : masks,
				bosses == null ? r.bosses() : bosses, open == null ? r.open() : open);
	}

	static Rules chosen() { return Rules.parse(GameSettings.getString(KEY, "")); }

	/** The same for a run that was somebody's own, which stays one that can be lost. */
	static Rules chosen(boolean own) {
		Rules r = chosen();
		return own ? new Rules(r.fast(), r.rewards(), r.masks(), r.bosses(), false) : r;
	}
}
