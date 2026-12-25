package spdcoop.soundtrack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Decides what plays when. In the dungeon the silent ambience never stops; it is alone for a while,
 * then has one of the overlays on it, then is alone again. Every overlay is heard before any repeats, and half
 * of the time it is one of its corrupted takes; some are never heard without that.
 */
final class Score {
	/** BETWEEN is a loading screen or a visit to the alchemy pot: what plays goes on. */
	enum Where { MENU, DUNGEON, BETWEEN }

	static final float BOSS_FADE = 3f;
	private static final float FADE = 1f, CUT = 0.5f;
	private static final float ALONE_MIN = 10f, ALONE_MAX = 20f;

	private enum Mood { WANDER, BUILD_UP, BUILD_UP_ENDS, FIGHT, FIGHT_ENDS }

	private static final class Line {
		float level, target, perSecond;
	}

	private final Deck deck;
	private final Random random;
	private final Map<Clip, Line> lines = new EnumMap<>(Clip.class);
	private final List<Clip> bag = new ArrayList<>();
	private Mood mood = Mood.WANDER;
	private Clip overlay, last;
	/** Seconds until the overlay ends, or without one until the next begins. */
	private float left;
	/** Seconds until the boss's fade is over. */
	private float fade;
	/** The floor we were on last, 0 when we come from the menu. */
	private int depth;
	private boolean inDungeon, fromMenu, arrival;
	/** Seconds in the dungeon for which there is no piano. */
	private float noPiano;
	private static final float FALL = 2;

	Score(Deck deck, Random random) {
		this.deck = deck;
		this.random = random;
	}

	void tick(float dt, Where where, int depth, BossWatch.Boss boss) {
		if (where == Where.MENU) menu();
		else if (where == Where.DUNGEON) dungeon(dt, depth, boss);
		mix(dt);
	}

	/** The game would play its own sound for going down: a new floor, or a new run. The piano takes its place. */
	void arrived() { arrival = true; }

	/** The hero falls, which is another way down and has a sound of its own. The new floor may have been there a moment before we are told. */
	void fell() {
		arrival = false;
		noPiano = FALL;
		if (overlay == Clip.BROKEN_PIANO && left > overlay.seconds - FALL) endOverlay(CUT);
	}

	/** Stops everything and forgets where we were. */
	void clear() {
		for (Clip c : lines.keySet()) deck.stop(c);
		lines.clear();
		bag.clear();
		mood = Mood.WANDER;
		overlay = last = null;
		depth = 0;
		inDungeon = fromMenu = arrival = false;
		noPiano = 0;
	}

	private void menu() {
		fromMenu = true;
		arrival = false;
		if (inDungeon || lines.isEmpty()) {
			for (Clip c : lines.keySet()) if (c != Clip.MENU) drop(c, FADE);
			overlay = null;
			mood = Mood.WANDER;
			inDungeon = false;
			depth = 0;
			// It may be fading out, or be an overlay that would end.
			if (lines.containsKey(Clip.MENU)) stop(Clip.MENU);
			play(Clip.MENU, true, 0, FADE);
		}
	}

	private void dungeon(float dt, int depth, BossWatch.Boss boss) {
		if (!inDungeon) {
			inDungeon = true;
			if (lines.containsKey(Clip.MENU)) drop(Clip.MENU, FADE);
			play(Clip.SILENT, true, 0, FADE);
			alone();
		}
		// A network game starts without the game's sound for it, so the first floor counts by itself.
		boolean entered = fromMenu && depth == 1;
		// Where a boss waits, the build-up says it all.
		if ((arrival || entered || this.depth != 0 && depth > this.depth) && boss == BossWatch.Boss.NONE && noPiano <= 0) piano();
		noPiano -= dt;
		fromMenu = arrival = false;
		this.depth = depth;

		switch (mood) {
			case WANDER -> {
				if (boss == BossWatch.Boss.WAITING) {
					endOverlay(FADE);
					play(Clip.BUILD_UP, true, 1, 0);
					mood = Mood.BUILD_UP;
				} else if (boss == BossWatch.Boss.SEEN) {
					endOverlay(FADE);
					fight();
				}
			}
			case BUILD_UP -> {
				if (boss == BossWatch.Boss.SEEN) {
					drop(Clip.BUILD_UP, BOSS_FADE);
					endOverlay(BOSS_FADE);
					fade = BOSS_FADE;
					mood = Mood.BUILD_UP_ENDS;
				} else if (boss == BossWatch.Boss.NONE) wander(Clip.BUILD_UP, FADE);
			}
			case BUILD_UP_ENDS -> {
				if ((fade -= dt) > 0) break;
				if (boss == BossWatch.Boss.SEEN) fight();
				else wander(null, 0);
			}
			case FIGHT -> {
				if (boss == BossWatch.Boss.SEEN) break;
				drop(Clip.BOSS, BOSS_FADE);
				fade = BOSS_FADE;
				mood = Mood.FIGHT_ENDS;
			}
			case FIGHT_ENDS -> {
				if ((fade -= dt) <= 0) wander(null, 0);
			}
		}

		if (overlay != null) {
			if ((left -= dt) <= 0) endOverlay(CUT);
		} else if (mood == Mood.WANDER && (left -= dt) <= 0) {
			Clip c = next();
			overlay(c, c.neverClean() || c.corrupted > 0 && random.nextBoolean() ? 1 + random.nextInt(c.corrupted) : 0);
		}
	}

	private void piano() {
		endOverlay(CUT);
		if (lines.containsKey(Clip.BROKEN_PIANO)) stop(Clip.BROKEN_PIANO);
		bag.remove(Clip.BROKEN_PIANO);
		overlay(Clip.BROKEN_PIANO, 0);
	}

	private void fight() {
		play(Clip.BOSS, true, 1, 0);
		mood = Mood.FIGHT;
	}

	private void wander(Clip ending, float seconds) {
		if (ending != null) drop(ending, seconds);
		mood = Mood.WANDER;
		if (overlay == null) alone();
	}

	private void alone() { left = ALONE_MIN + random.nextFloat() * (ALONE_MAX - ALONE_MIN); }

	private Clip next() {
		if (bag.isEmpty()) {
			bag.addAll(Clip.OVERLAYS);
			Collections.shuffle(bag, random);
			// The end of one round and the start of the next must not be the same recording.
			if (bag.get(0) == last) Collections.swap(bag, 0, bag.size() - 1);
		}
		return bag.remove(0);
	}

	private void overlay(Clip clip, int take) {
		if (lines.containsKey(clip)) stop(clip); // still fading out from before
		play(clip, take, false, 1, 0);
		overlay = last = clip;
		left = clip.seconds;
	}

	private void endOverlay(float seconds) {
		if (overlay == null) return;
		drop(overlay, seconds);
		overlay = null;
		alone();
	}

	// ---- levels ----

	private void play(Clip clip, boolean loop, float from, float seconds) { play(clip, 0, loop, from, seconds); }

	private void play(Clip clip, int take, boolean loop, float from, float seconds) {
		Line l = lines.get(clip);
		if (l == null) {
			lines.put(clip, l = new Line());
			l.level = from;
			deck.start(clip, take, loop, from);
		}
		l.target = 1;
		l.perSecond = seconds > 0 ? 1 / seconds : Float.MAX_VALUE;
	}

	private void drop(Clip clip, float seconds) {
		Line l = lines.get(clip);
		if (l == null) return;
		l.target = 0;
		l.perSecond = l.level / seconds;
	}

	private void stop(Clip clip) {
		deck.stop(clip);
		lines.remove(clip);
	}

	private void mix(float dt) {
		for (Iterator<Map.Entry<Clip, Line>> i = lines.entrySet().iterator(); i.hasNext(); ) {
			Map.Entry<Clip, Line> e = i.next();
			Line l = e.getValue();
			if (l.level != l.target) {
				float step = l.perSecond * dt;
				l.level = l.level < l.target ? Math.min(l.target, l.level + step) : Math.max(l.target, l.level - step);
				deck.level(e.getKey(), l.level);
			}
			if (l.target == 0 && l.level <= 0.001f) {
				deck.stop(e.getKey());
				i.remove();
			}
		}
	}
}
