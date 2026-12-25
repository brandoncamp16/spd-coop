package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.effects.FloatingText;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import spdcoop.api.TurnView;
import spdcoop.realtime.Acts;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.Settings;
import spdcoop.realtime.logic.Move;
import spdcoop.realtime.logic.MoveLog;
import spdcoop.realtime.logic.TurnQueue;

/**
 * What everyone in a fight did, does and is about to do, as sentences one below the other. What happens
 * now is white, with a mark before it, and the list slides up as the next thing happens.
 */
public final class TurnList extends Component {
	/** The size of its writing and the distance from line to line. The chat has the same. */
	public static final int SIZE = 6;
	public static final float LINE = 8;
	/** How far its writing is from the edge of the screen. The chat's is as far. */
	public static final float LEFT = 12;
	private static final int PAST = 3, COMING = 2;
	public static final float INDENT = 6;
	private static final float FADE = 0.3f;
	private static final int YOU = 0xF2C05C, FOE = 0xE8705F, PLAIN = 0xC8C8C0;
	private static final int[] FRIENDS = {0x6FB7E0, 0x8FD08A, 0xC79BE8, 0xE8A6C0};

	/** The names of the other players, by actor. Null for anyone else. */
	public static Function<Char, String> names = c -> null;
	/** How far down the other players' portraits reach, or 0. */
	public static Supplier<Float> below = () -> 0f;

	private static final MoveLog LOG = new MoveLog();

	private final List<Row> rows = new ArrayList<>();
	/** The mark before what happens now: a triangle of three columns. */
	private final ColorBlock[] pointer = new ColorBlock[3];
	private float strength;
	/** The other players, in the order of their colours. */
	private static List<Integer> friends = List.of();

	/** One line: whose, what, and what came of it. Its texts are only made again when they change. */
	private final class Row {
		private final RenderedTextBlock who = write(), what = write(), result = write();
		private Image icon;
		private int iconIs = -1;

		void hide() {
			who.visible = what.visible = result.visible = false;
			if (icon != null) icon.visible = false;
		}

		void show(String whose, int color, String does, String came, int cameColor, int iconNo, float top, float near, float alpha) {
			set(who, whose, mix(color, near));
			set(what, does, mix(PLAIN, near));
			set(result, came, cameColor);
			if (iconNo != iconIs) {
				if (icon != null) {
					icon.killAndErase();
					TurnList.this.remove(icon);
				}
				icon = null;
				iconIs = iconNo;
				if (iconNo >= 0) {
					icon = new Image(Assets.Effects.TEXT_ICONS);
					icon.frame(FloatingText.iconFilm.get(iconNo));
					add(icon);
				}
			}
			float at = put(who, x + INDENT, top, alpha);
			at = put(what, at - 1, top, alpha);
			if (icon != null) {
				icon.visible = !came.isEmpty();
				icon.x = at + 1;
				icon.y = top - 1;
				icon.alpha(alpha);
				PixelScene.align(icon);
				at = icon.x + icon.width() + 1;
			}
			put(result, at, top, alpha);
		}

		private float put(RenderedTextBlock t, float left, float top, float alpha) {
			t.visible = !t.text().isEmpty();
			if (!t.visible) return left;
			Words.place(t, left, top);
			t.alpha(alpha);
			return t.right() + 2;
		}
	}

	private RenderedTextBlock write() {
		RenderedTextBlock t = PixelScene.renderTextBlock(SIZE);
		t.setHightlighting(false); // names are not markup
		add(t);
		return t;
	}

	private static void set(RenderedTextBlock t, String text, int color) {
		if (!text.equals(t.text())) t.text(text);
		t.hardlight(color);
	}

	public TurnList() {
		LOG.clear();
		for (int i = 0; i < pointer.length; i++) add(pointer[i] = new ColorBlock(1, 5 - 2 * i, 0xFFFFFFFF));
		for (int i = 0; i < PAST + COMING + 2; i++) rows.add(new Row());
		visible = false;
	}

	/** Something was done, wherever the rules run. What the player cannot see is left out. */
	public static void add(Acts.Act a) {
		if (!RealTime.showsFight() || Dungeon.hero == null) return;
		Char by = a.by(), at = a.target();
		boolean friend = by instanceof Hero;
		if (!friend && !seen(by) && at != Dungeon.hero) return;
		if (!friend && by.alignment == Char.Alignment.NEUTRAL) return;
		String whom = at == null ? a.item() : at == Dungeon.hero ? "you" : seen(at) ? name(at) : "something";
		String text = (by == Dungeon.hero ? a.what().you : a.what().other) + (whom.isEmpty() ? "" : " " + whom);
		LOG.add(by.id(), a.what(), at == null ? 0 : at.id(), a.damage(), a.icon(), friend || seen(by) ? subject(by) : "Something", text, RealTime.shownTime());
	}

	private static boolean seen(Char c) { return c.invisible <= 0 && c.pos >= 0 && c.pos < Dungeon.level.length() && Dungeon.level.heroFOV[c.pos]; }

	/** A player's name with a capital, or a creature's with all of them. */
	private static String name(Char c) {
		String is = names.apply(c);
		return is == null ? Words.title(c.name()) : Messages.capitalize(is);
	}

	private static String subject(Char c) { return c == Dungeon.hero ? "You" : name(c); }

	private static int color(int id) {
		if (Dungeon.hero != null && id == Dungeon.hero.id()) return YOU;
		int n = friends.indexOf(id);
		if (n >= 0) return FRIENDS[n % FRIENDS.length];
		return Actor.findById(id) instanceof Char c && c.alignment == Char.Alignment.ALLY ? FRIENDS[1] : FOE;
	}

	@Override
	public void update() {
		super.update();
		if (RealTime.replica == null) for (Acts.Act a : RealTime.takeActs()) add(a);
		boolean on = Settings.turnView() == TurnView.TEXT && RealTime.showsFight() && Dungeon.hero != null;
		strength = Math.max(0, Math.min(1, strength + (on ? Game.elapsed : -Game.elapsed) / FADE));
		visible = strength > 0 && Dungeon.hero != null;
		if (!visible) {
			LOG.clear();
			return;
		}
		LOG.slide(Game.elapsed);
		arrange();
	}

	private void arrange() {
		friends = TurnTrack.friends().stream().map(Actor::id).toList();
		float top = Math.max(y, below.get());
		List<MoveLog.Line> lines = LOG.lines();
		List<Integer> next = lines.isEmpty() && !RealTime.showsFight() ? List.of() : coming(lines);
		float middle = lines.isEmpty() ? 0 : LOG.middle();
		int first = (int) Math.floor(middle) - PAST;
		// With nothing done yet the first to act takes the place of the current move, unmarked.
		for (int i = first; i < first + rows.size(); i++) {
			Row r = rows.get(Math.floorMod(LOG.first() + i, rows.size())); // a move stays in its row as it slides up, so its texts stay too
			float away = i - middle;
			float alpha = strength * alpha(away);
			MoveLog.Line l = i >= 0 && i < lines.size() ? lines.get(i) : null;
			int ahead = i - lines.size();
			if (alpha <= 0 || l == null && (ahead < 0 || ahead >= next.size())) {
				r.hide();
				continue;
			}
			float at = top + (PAST + away) * LINE, near = Math.max(0, 1 - Math.abs(away));
			if (l != null) result(r, l, at, near, alpha);
			else {
				int id = next.get(ahead);
				String plan = id == Dungeon.hero.id() ? plan() : null;
				String whose = id == Dungeon.hero.id() ? plan == null ? "Your" : "You" : name((Char) Actor.findById(id)) + "'s";
				r.show(whose, color(id), plan == null ? "turn" : plan, "", PLAIN, -1, at, 0, alpha);
			}
		}
		for (int i = 0; i < pointer.length; i++) {
			pointer[i].visible = !lines.isEmpty();
			pointer[i].x = x + 1 + i;
			pointer[i].y = top + PAST * LINE + 1 + i;
			pointer[i].alpha(strength);
		}
	}

	private void result(Row r, MoveLog.Line l, float at, float near, float alpha) {
		boolean party = Dungeon.hero != null && (l.who() == Dungeon.hero.id() || Actor.findById(l.who()) instanceof Hero);
		String came = switch (l.what()) {
			case HIT -> Integer.toString(l.damage());
			case MISS -> party ? "Missed" : "Dodged";
			default -> "";
		};
		int icon = l.what() == Move.HIT ? l.icon() : -1;
		r.show(l.whose(), color(l.who()), l.times() > 1 ? l.text() + " x" + l.times() : l.text(), came, l.what() == Move.HIT ? CharSprite.NEGATIVE : CharSprite.NEUTRAL, icon, at, near, alpha);
	}

	/** Solid now, softer before and after, gone where the list ends. */
	private static float alpha(float away) {
		if (away <= -PAST - 1 || away >= COMING + 1) return 0;
		float a = away < 0 ? 1 + 0.2f * away : 1 - 0.2f * away;
		if (away < -PAST) a *= away + PAST + 1;
		if (away > COMING) a *= COMING + 1 - away;
		return a;
	}

	private static List<Integer> coming(List<MoveLog.Line> lines) {
		List<TurnQueue.Entry> all = new ArrayList<>();
		for (Char c : TurnTrack.fighters()) if (c.isAlive()) all.add(new TurnQueue.Entry(c.id(), TurnTrack.LOG.end(c.id())));
		return TurnQueue.next(all, lines.isEmpty() ? 0 : lines.get(lines.size() - 1).who(), RealTime.shownTime(), COMING);
	}

	/** What the player already asked for, or null. */
	private static String plan() {
		HeroAction a = Dungeon.hero.curAction;
		if (a instanceof HeroAction.Attack t && t.target != null) return Move.MISS.you + " " + (seen(t.target) ? name(t.target) : "something");
		if (a instanceof HeroAction.Move) return Move.STEP.you;
		if (a instanceof HeroAction.OpenChest) return Move.OPEN.you + " a chest";
		if (a instanceof HeroAction.Unlock) return Move.UNLOCK.you + " a door";
		return null;
	}

	private static int mix(int color, float white) {
		int out = 0;
		for (int s = 0; s < 24; s += 8) out |= Math.round((color >> s & 255) * (1 - white) + 255 * white) << s;
		return out;
	}
}
