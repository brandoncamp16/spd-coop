package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.watabou.noosa.BitmapText;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.PointF;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import spdcoop.api.Balance;
import spdcoop.api.TurnView;
import spdcoop.realtime.Hits;
import spdcoop.realtime.Pace;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.RtMob;
import spdcoop.realtime.Settings;
import spdcoop.realtime.logic.TurnLog;
import spdcoop.realtime.logic.TurnMeter;

/**
 * Who takes which turn in a fight, a row for each: the player, their friends, then the closest enemies.
 * The turns run from right to left through a line that stands for now. What is over fades out behind it,
 * and what will probably come next waits, faded, ahead. A turn that hurt somebody has the damage on it.
 */
public final class TurnTrack extends Component {
	public static final float WIDTH = 84;
	/** The turns of everyone on the floor, on {@link RealTime#shownTime}. A host's window adds them as it is told. */
	public static final TurnLog LOG = new TurnLog();

	private static final int ROWS = 6;
	private static final float ROW = 10, ICON = 11, PAST = 2.3f, AHEAD = 2f, SOFT = 0.25f, FADE = 0.3f;
	private static final int MINE = 0xF2C05C, FRIEND = 0x6FB7E0, FOE = 0xD0503F;

	private final ColorBlock back = new ColorBlock(1, 1, 0xFF000000), line = new ColorBlock(1, 1, 0xFFFFFFFF);
	private final List<Image> icons = new ArrayList<>();
	private final Group bars = new Group(), numbers = new Group();
	private final List<ColorBlock> blocks = new ArrayList<>();
	/** Each number twice, the first of the two being its shadow. */
	private final List<BitmapText> texts = new ArrayList<>();
	private List<Char> shown = List.of();
	private int used, written;
	private float strength;

	public TurnTrack() {
		LOG.clear();
		add(back);
		for (int i = 0; i < ROWS; i++) {
			Image icon = new Image();
			icons.add(icon);
			add(icon);
		}
		add(bars);
		add(line);
		add(numbers);
		visible = false;
	}

	@Override
	public void update() {
		super.update();
		if (RealTime.replica == null) for (Hits.Hit h : RealTime.takeHits()) LOG.hit(h.by(), h.real(), h.damage());
		boolean fight = RealTime.showsFight();
		if (fight && RealTime.replica == null) watch(); // the list of moves goes by these turns too
		if (Settings.turnView() != TurnView.BARS) {
			visible = false;
			strength = 0;
			return;
		}
		if (fight) shown = fighters();
		// The rows stay for a moment when the fight is over, and fade out.
		boolean on = fight && shown.size() > 1;
		strength = Math.max(0, Math.min(1, strength + (on ? Game.elapsed : -Game.elapsed) / FADE));
		visible = strength > 0 && Dungeon.hero != null;
		if (visible) arrange();
	}

	/** With the rules running in this window, everyone's turns can be looked up. */
	private static void watch() {
		if (RealTime.frozen()) return;
		float now = RealTime.shownTime(), second = RealTime.turnSeconds();
		TurnMeter hero = ((RtHero) Dungeon.hero).spdcoop$turn();
		LOG.add(Dungeon.hero.id(), hero.from(), hero.until());
		for (Mob m : Dungeon.level.mobs) {
			TurnMeter t = ((RtMob) m).spdcoop$turn();
			if (t.until() > RealTime.world() && Pace.byTurns(m))
				LOG.add(m.id(), now + (t.from() - RealTime.world()) * second, now + (t.until() - RealTime.world()) * second);
		}
	}

	/** The other players on this floor. The game makes a new list of everyone for whoever asks, so nobody asks when playing alone. */
	static List<Hero> friends() {
		if (RealTime.replica == null) return List.of();
		List<Hero> out = new ArrayList<>();
		for (Char c : Actor.chars()) if (c instanceof Hero h && h != Dungeon.hero) out.add(h);
		return out;
	}

	/** Only who the player can see, apart from friends: this must not tell of enemies round the corner. */
	static List<Char> fighters() {
		float now = RealTime.shownTime();
		List<Char> out = new ArrayList<>(), foes = new ArrayList<>();
		out.add(Dungeon.hero);
		for (Hero h : friends()) if (h.isAlive() && (LOG.fights(h.id(), now) || Dungeon.level.heroFOV[h.pos])) out.add(h);
		for (Mob m : Dungeon.level.mobs)
			if (m.isAlive() && m.alignment == Char.Alignment.ENEMY && m.invisible <= 0 && Dungeon.level.heroFOV[m.pos] && LOG.fights(m.id(), now)) foes.add(m);
		foes.sort(Comparator.comparingInt((Char c) -> Dungeon.level.distance(c.pos, Dungeon.hero.pos)).thenComparingInt(Actor::id));
		foes = new ArrayList<>(foes.subList(0, Math.min(foes.size(), Math.max(1, ROWS - out.size()))));
		foes.sort(Comparator.comparingInt(Actor::id)); // rows do not trade places as enemies move about
		out.addAll(foes);
		return out.subList(0, Math.min(ROWS, out.size()));
	}

	private void arrange() {
		used = written = 0;
		float now = RealTime.shownTime(), beat = Balance.get().combatTurn();
		float left = x + ICON, scale = (width - ICON - 1) / ((PAST + AHEAD) * beat), at = left + PAST * beat * scale;
		float onBeat = LOG.end(shown.get(shown.size() - 1).id()); // an enemy's
		back.x = x;
		back.y = y;
		back.size(width, shown.size() * ROW + 1);
		back.alpha(0.45f * strength);
		for (int row = 0; row < ROWS; row++) {
			Image icon = icons.get(row);
			icon.visible = row < shown.size() && shown.get(row).sprite != null;
			if (!icon.visible) continue;
			Char c = shown.get(row);
			float top = y + 1 + row * ROW;
			icon.copy(c.sprite);
			// A copy shares its size with the original: changing that one would shrink the creature itself.
			float size = Math.min(0.6f, (ROW - 1) / Math.max(c.sprite.width, c.sprite.height));
			icon.scale = new PointF(size, size);
			icon.x = x + (ICON - icon.width()) / 2;
			icon.y = top + (ROW - 1 - icon.height()) / 2;
			icon.alpha(strength);
			int color = c == Dungeon.hero ? MINE : c instanceof Hero ? FRIEND : FOE;
			for (TurnLog.Turn t : LOG.between(c.id(), now, now - PAST * beat, now + AHEAD * beat, beat, onBeat)) {
				float from = Math.max(left, at + (t.from() - now) * scale), until = Math.min(x + width - 1, at + (t.until() - now) * scale - 1);
				if (until - from < 0.5f) continue;
				block(from, top + 1, until - from, color, strength * alpha(t, now, beat));
				int damage = LOG.damage(c.id(), t);
				if (damage > 0) number(damage, (from + until) / 2, top + 1, left, strength * Math.min(1, 2 * (1 - (now - t.until()) / (PAST * beat))));
			}
		}
		for (int i = used; i < blocks.size(); i++) blocks.get(i).visible = false;
		for (int i = written; i < texts.size(); i++) texts.get(i).visible = false;
		line.x = at;
		line.y = y;
		line.size(1, back.height());
		line.alpha(0.9f * strength);
	}

	/** Bright while it is being taken, softer before and after, and gone at the edges. */
	private static float alpha(TurnLog.Turn t, float now, float beat) {
		float past = now - t.until(), ahead = t.from() - now, away = Math.max(0, Math.max(past, ahead));
		float faded = past > 0 ? 0.5f * (1 - past / (PAST * beat)) : 0.5f * (1 - 0.7f * away / (AHEAD * beat));
		float a = Math.max(0, faded) + (away < SOFT ? 0.5f * (1 - away / SOFT) : 0);
		return t.kind() == TurnLog.Kind.WAIT ? a * 0.3f : Math.min(1, a);
	}

	private void block(float left, float top, float w, int color, float alpha) {
		if (used == blocks.size()) {
			ColorBlock b = new ColorBlock(1, 1, 0xFFFFFFFF);
			blocks.add(b);
			bars.add(b);
		}
		ColorBlock b = blocks.get(used++);
		b.visible = true;
		b.x = left;
		b.y = top;
		b.size(w, ROW - 3);
		b.hardlight(color);
		b.alpha(alpha);
	}

	/** In the middle of its turn, as far as there is room. */
	private void number(int damage, float middle, float top, float left, float alpha) {
		String is = Integer.toString(damage);
		for (int i = 0; i < 2; i++) {
			if (written == texts.size()) {
				BitmapText t = new BitmapText(PixelScene.pixelFont);
				t.hardlight(i == 0 ? 0x000000 : 0xFFFFFF);
				texts.add(t);
				numbers.add(t);
			}
			BitmapText t = texts.get(written++);
			if (!is.equals(t.text())) {
				t.text(is);
				t.measure();
			}
			t.x = PixelScene.align(PixelScene.uiCamera, Math.max(left, Math.min(x + width - t.width(), middle - t.width() / 2))) + (1 - i) * 0.5f;
			t.y = PixelScene.align(PixelScene.uiCamera, top + (ROW - 3 - t.baseLine()) / 2) + (1 - i) * 0.5f;
			t.alpha(Math.max(0, alpha));
			t.visible = true;
		}
	}
}
