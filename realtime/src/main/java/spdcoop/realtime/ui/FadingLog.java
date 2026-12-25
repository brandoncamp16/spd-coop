package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.Game;
import com.watabou.noosa.ui.Component;
import java.util.ArrayList;
import java.util.List;
import spdcoop.realtime.Settings;
import spdcoop.realtime.logic.LogFade;

/**
 * What the game's log looks like: every message begins a line of its own, in the size of the turn list. The
 * newest and as many above it as the player wants are solid. Older ones slide up as new ones come, and fade out.
 */
public final class FadingLog {
	/** As far above the player's portrait as the turn list is below the friends'. The game leaves 2 by itself. */
	private static final float RAISED = 8;
	/** How fast a line gets to its place and its strength, per second. */
	private static final float PACE = 9;

	private record Line(String text, int color) {}

	/** Outlives the dungeon screen, which is made anew for every floor. */
	private static final List<Line> lines = new ArrayList<>();

	private static final class Shown {
		final RenderedTextBlock text;
		float alpha;

		Shown(RenderedTextBlock text, float alpha) {
			this.text = text;
			this.alpha = alpha;
		}
	}

	private final Component owner;
	/** Oldest first, like the lines. */
	private final List<Shown> shown = new ArrayList<>();
	/** How far the lines still have to slide up. */
	private float below;
	/** The player's choice when they were last put up. */
	private int above;

	public FadingLog(Component owner) {
		this.owner = owner;
		fill();
	}

	private void fill() {
		above = Settings.logLines();
		for (int i = 0; i < lines.size(); i++) show(lines.get(i), LogFade.alpha(lines.size() - 1 - i, 0, above));
	}

	public static void wipe() { lines.clear(); }

	/** One message as the game logs it, with its colour in front. */
	public void add(String text) {
		if (text.equals(GLog.NEW_LINE)) return;
		int color = CharSprite.DEFAULT;
		String[] marks = {GLog.POSITIVE, GLog.NEGATIVE, GLog.WARNING, GLog.HIGHLIGHT};
		int[] colors = {CharSprite.POSITIVE, CharSprite.NEGATIVE, CharSprite.WARNING, CharSprite.NEUTRAL};
		for (int i = 0; i < marks.length; i++) {
			if (!text.startsWith(marks[i])) continue;
			text = text.substring(marks[i].length());
			color = colors[i];
			break;
		}
		if (text.isBlank()) return;
		Line l = new Line(text, color);
		lines.add(l);
		if (lines.size() > LogFade.seen(LogFade.MOST)) lines.remove(0);
		below += height(show(l, 0));
	}

	private Shown show(Line l, float alpha) {
		RenderedTextBlock t = PixelScene.renderTextBlock(TurnList.SIZE);
		t.setHightlighting(false); // what players write is not markup
		t.text(l.text, width());
		t.hardlight(l.color);
		owner.add(t);
		Shown s = new Shown(t, alpha);
		shown.add(s);
		return s;
	}

	private int width() { return Math.max(40, (int) (Math.min(owner.width(), QuickBox.beside - 2 - owner.left()) - TurnList.LEFT)); }

	private static float height(Shown s) { return LogFade.rows(s.text.nLines) * TurnList.LINE; }

	public void update() {
		if (lines.isEmpty() && !shown.isEmpty() || above != Settings.logLines()) {
			for (Shown s : shown) remove(s);
			shown.clear();
			fill();
		}
		float step = Math.min(1, Game.elapsed * PACE);
		below = below < 0.25f ? 0 : below * (1 - step);
		float bottom = owner.top() - (SPDSettings.interfaceSize() > 0 ? RAISED : 0), up = 0;
		for (int i = shown.size() - 1, age = 0; i >= 0; i--, age++) {
			Shown s = shown.get(i);
			if (s.text.maxWidth() != width()) s.text.maxWidth(width());
			float want = LogFade.alpha(age, up / TurnList.LINE, above);
			s.alpha += (want - s.alpha) * step;
			if (want == 0 && s.alpha < 0.02f) {
				remove(s);
				shown.remove(i);
				continue;
			}
			up += height(s);
			Words.place(s.text, owner.left() + TurnList.LEFT, bottom - up + below + (TurnList.LINE - TurnList.SIZE));
			s.text.alpha(s.alpha);
		}
	}

	private void remove(Shown s) {
		s.text.destroy();
		owner.remove(s.text);
	}
}
