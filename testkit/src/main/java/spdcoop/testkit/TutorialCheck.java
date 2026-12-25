package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.Rankings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfExperience;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.journal.Journal;
import com.watabou.utils.FileUtils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Tip;
import spdcoop.api.tutorial.TutorialPart;
import spdcoop.base.tutorial.Practice;
import spdcoop.base.tutorial.PracticeLevel;
import spdcoop.base.tutorial.Tutorials;

/** The tutorial: every mod brings its part, and the practice room leaves nothing behind. */
final class TutorialCheck {
	interface Report { void check(String name, boolean ok, String detail); }

	private TutorialCheck() {}

	static void run(Report r) {
		parts(r);
		noTrace(r);
		coop(r);
	}

	/** The co-op part by itself, and begun again and left without the bots. */
	private static void coop(Report r) {
		try {
			FileUtils.bundleToFile("multiplayer.dat", new com.watabou.utils.Bundle());
			Map<String, Integer> before = files();
			TutorialPart coop = Tutorials.parts().stream().filter(p -> "Co-op".equals(p.alone())).findFirst().orElseThrow();
			int offered = 0;
			for (int i = 0; i < 2; i++) {
				Practice.prepare(coop);
				List<Lesson> lessons = coop.lessons().stream().filter(Lesson::offered).toList();
				offered += lessons.size();
				for (Lesson l : lessons) if (l.text().isBlank() || l.reads()) offered = -100;
				Practice.stop();
			}
			r.check("the co-op part has eight lessons to do, each time", offered == 16, String.valueOf(offered));
			r.check("it leaves the saved co-op game as it was", before.containsKey("multiplayer.dat") && before.equals(files()), files().keySet().toString());
			FileUtils.deleteFile("multiplayer.dat");
		} catch (IOException e) {
			r.check("it leaves the saved co-op game as it was", false, e.toString());
		}
	}

	private static void parts(Report r) {
		List<String> names = new ArrayList<>(), asking = new ArrayList<>(), bad = new ArrayList<>();
		Set<String> ids = new HashSet<>(), titles = new HashSet<>();
		for (TutorialPart p : Tutorials.parts()) {
			names.add(p.name());
			if (p.asks()) asking.add(p.name());
			if (p.news().isBlank() || p.pages().isEmpty()) bad.add(p.name() + " says nothing");
			for (GuidePage g : p.pages()) if (!titles.add(g.title()) || g.text().get().isBlank()) bad.add("page " + g.title());
			for (Lesson l : p.lessons()) if (!ids.add(l.id) || l.title.isBlank()) bad.add("lesson " + l.id);
			for (Tip t : p.tips()) if (t.text().get().isBlank()) bad.add("tip " + t.id());
		}
		r.check("every mod teaches its own part", names.size() == 7 && bad.isEmpty(), names + " " + bad);
		r.check("real time, controller and co-op ask to play it", asking.equals(List.of("Real Time Combat", "Controller Support", "Co-op Multiplayer")), asking.toString());
	}

	private static void noTrace(Report r) {
		try {
			// A real game first, so that there is something to lose.
			GamesInProgress.selectedClass = HeroClass.WARRIOR;
			GamesInProgress.curSlot = 1;
			Badges.loadGlobal();
			Journal.loadGlobal();
			Dungeon.initSeed();
			Dungeon.init();
			Dungeon.newLevel();
			Dungeon.saveLevel(1);
			Dungeon.saveGame(1);
			Badges.saveGlobal(true);
			Journal.saveGlobal(true);
			Rankings.INSTANCE.load();
			Rankings.INSTANCE.save();
			boolean unknown = !Catalog.isSeen(PotionOfExperience.class);
			Map<String, Integer> before = files();

			Practice.prepare(null);
			Dungeon.init();
			boolean room = Dungeon.newLevel() instanceof PracticeLevel;
			Dungeon.hero.HP = 0;
			Dungeon.hero.die(null);
			boolean lives = Dungeon.hero.HP == Dungeon.hero.HT;
			Catalog.setSeen(PotionOfExperience.class);
			Badges.saveGlobal(true);
			Journal.saveGlobal(true);
			Dungeon.saveLevel(GamesInProgress.curSlot);
			Dungeon.saveGame(GamesInProgress.curSlot);
			Dungeon.deleteGame(1, true);
			Rankings.INSTANCE.save();
			Map<String, Integer> during = files();
			Practice.stop();
			Map<String, Integer> after = files();

			r.check("the practice room is the first floor, and nobody dies there", room && lives, room + " " + lives);
			r.check("practice leaves every file as it was", before.size() >= 4 && before.equals(during) && before.equals(after), before.keySet() + " / " + after.keySet());
			r.check("what was seen in practice is not in the catalog", unknown && !Catalog.isSeen(PotionOfExperience.class), "");
			r.check("the slot and the class are back, and games are saved again", !Practice.on() && GamesInProgress.curSlot == 1 && GamesInProgress.selectedClass == HeroClass.WARRIOR
					&& written(), "");
		} catch (IOException e) {
			r.check("practice leaves every file as it was", false, e.toString());
		}
	}

	private static boolean written() throws IOException {
		FileUtils.bundleToFile("after-practice.dat", new com.watabou.utils.Bundle());
		boolean there = FileUtils.fileExists("after-practice.dat");
		return FileUtils.deleteFile("after-practice.dat") && there;
	}

	private static Map<String, Integer> files() throws IOException {
		File dir = FileUtils.getFileHandle("").file();
		Map<String, Integer> out = new TreeMap<>();
		try (var all = Files.walk(dir.toPath())) {
			for (var f : (Iterable<java.nio.file.Path>) all.filter(Files::isRegularFile)::iterator) out.put(dir.toPath().relativize(f).toString(), Arrays.hashCode(Files.readAllBytes(f)));
		}
		return out;
	}
}
