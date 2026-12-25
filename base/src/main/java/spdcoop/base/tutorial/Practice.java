package spdcoop.base.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.journal.Journal;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.Game;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Room;
import spdcoop.api.tutorial.TutorialPart;

/**
 * The practice room: a game that never happened. While it is open nothing is written to the player's files
 * ({@code NoTraceMixin}), and afterwards what the game keeps in memory is read from them again.
 */
public final class Practice implements Room {
	/** Seconds that "Done" shows. */
	private static final float PRAISE = 1.2f;
	/** No saved game ever has this number. */
	private static final int SLOT = 9999;

	private static Practice open;

	private final Course course;
	private final HeroClass classBefore = GamesInProgress.selectedClass;
	private final int slotBefore = GamesInProgress.curSlot;
	private boolean begun, read, finished;
	/** The last lesson was not in this room, and the player may still be where it was. */
	private boolean elsewhere;
	private float praise = -1;

	private Practice(List<Lesson> lessons) { course = new Course(lessons); }

	public static boolean on() { return open != null; }

	/** Opens the room, for the lessons of all mods or of this one only. Called from outside a game. */
	static void start(TutorialPart only) {
		prepare(only);
		InterlevelScene.mode = InterlevelScene.Mode.DESCEND;
		Game.switchScene(InterlevelScene.class);
	}

	/** Everything but the screen. */
	public static void prepare(TutorialPart only) {
		if (open != null) stop();
		// What is known now is written down, to be read again afterwards.
		Badges.loadGlobal();
		Journal.loadGlobal();
		Badges.saveGlobal(true);
		Journal.saveGlobal(true);
		List<Lesson> lessons = new ArrayList<>();
		for (TutorialPart p : only == null ? Tutorials.parts() : List.of(only)) lessons.addAll(p.lessons());
		open = new Practice(lessons);
		for (TutorialPart p : Tutorials.parts()) p.begins();
		Dungeon.hero = null;
		Dungeon.daily = Dungeon.dailyReplay = false;
		Dungeon.initSeed();
		ActionIndicator.clearAction();
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		GamesInProgress.curSlot = SLOT;
	}

	/** Called by whatever screen comes after it. */
	public static void stop() {
		Practice p = open;
		if (p == null) return;
		if (p.begun) p.course.now().end();
		for (TutorialPart part : Tutorials.parts()) part.ends();
		Actor.clear();
		Dungeon.hero = null;
		Dungeon.level = null;
		ActionIndicator.clearAction();
		GamesInProgress.setUnknown(SLOT);
		GamesInProgress.selectedClass = p.classBefore;
		GamesInProgress.curSlot = p.slotBefore;
		Badges.unload();
		Journal.unload();
		open = null; // from here on files are written again
		Badges.loadGlobal();
		Journal.loadGlobal();
	}

	public static void leave() { Game.switchScene(TitleScene.class); }

	/** The one on the screen now, or null. */
	static Practice current() { return open; }

	/** Called every frame of the dungeon. */
	public static void frame() { if (open != null) open.step(); }

	private void step() {
		if (finished || Dungeon.hero == null || Dungeon.level == null) return;
		if (praise >= 0) {
			praise -= Game.elapsed;
			if (praise >= 0 || GameScene.showingWindow()) {
				praise = Math.max(0, praise);
				return;
			}
			next();
		}
		if (!begun) {
			// A lesson may change the room only while nobody is in the middle of something.
			if (!Dungeon.hero.ready && !elsewhere || GameScene.showingWindow()) return;
			if (course.now() == null && course.next() == null) {
				finish();
				return;
			}
			elsewhere = course.now().elsewhere();
			clear();
			begun = true;
			read = false;
			if (course.now().reads()) show(course.now());
			else course.now().begin(this);
			return;
		}
		Lesson l = course.now();
		if (l.reads() ? read : l.done(this)) {
			Tutorials.saw(l.id);
			praise = l.reads() ? 0 : PRAISE;
		} else {
			l.frame(this);
		}
	}

	private void next() {
		if (begun) {
			course.now().end();
			elsewhere = course.now().elsewhere();
		}
		begun = false;
		praise = -1;
		course.next();
	}

	/** On to the next one, done or not. */
	public static void skip() { if (open != null && !open.finished && open.course.now() != null) open.next(); }

	private void show(Lesson l) {
		GameScene.show(new WndOptions(l.title, l.text(), "Next") {
			@Override protected void onSelect(int index) { read = true; }

			@Override public void onBackPressed() {
				super.onBackPressed();
				read = true;
			}
		});
	}

	private void finish() {
		finished = true;
		clear();
		GameScene.show(new WndOptions("That's All", "You can read all of this again in the journal's _Guide_, below the game's own pages. To play the tutorial again, look for it in the _Gameplay Settings_.",
				"Back To The Title", "Stay Here") {
			@Override protected void onSelect(int index) { if (index == 0) leave(); }
		});
	}

	/** For the box at the top: what to do now, or null when there is nothing. */
	String text() { return !begun ? null : course.now().reads() ? null : praise >= 0 ? "Done!" : course.now().text(); }
	String title() { return course.number() + " / " + course.count() + "  " + course.now().title; }
	boolean praising() { return praise >= 0; }

	// ---- the room

	private void clear() {
		if (elsewhere) return;
		Level l = Dungeon.level;
		for (Mob m : new ArrayList<>(l.mobs)) {
			m.HP = 0;
			Actor.remove(m);
			l.mobs.remove(m);
			if (m.sprite != null) m.sprite.killAndErase();
		}
		for (Heap h : new ArrayList<>(l.heaps.valueList())) h.destroy();
		Dungeon.hero.checkVisibleMobs();
	}

	@Override
	public Char rat(int steps, int health, boolean tame) {
		TrainingRat r = new TrainingRat(health, tame);
		r.pos = free(steps);
		GameScene.add(r);
		if (!tame) r.beckon(Dungeon.hero.pos);
		Dungeon.hero.checkVisibleMobs();
		return r;
	}

	@Override
	public void give(Item item) {
		item.identify();
		item.collect();
	}

	@Override
	public int leave(Item item, int steps) {
		int cell = free(steps);
		Heap h = Dungeon.level.drop(item.identify(), cell);
		if (h.sprite != null) h.sprite.drop();
		return cell;
	}

	/** An empty cell about this far from the hero, straight up or down or to a side if there is one. */
	private static int free(int steps) {
		Level l = Dungeon.level;
		int from = Dungeon.hero.pos, best = from, score = Integer.MAX_VALUE;
		for (int c = 0; c < l.length(); c++) {
			if (!l.passable[c] || Actor.findChar(c) != null || l.heaps.get(c) != null || l.getTransition(c) != null) continue;
			int dx = Math.abs(c % l.width() - from % l.width()), dy = Math.abs(c / l.width() - from / l.width());
			int s = 10 * Math.abs(Math.max(dx, dy) - steps) + Math.min(dx, dy);
			if (c != from && s < score) {
				score = s;
				best = c;
			}
		}
		return best;
	}
}
