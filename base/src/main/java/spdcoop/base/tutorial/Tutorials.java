package spdcoop.base.tutorial;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.Game;
import com.watabou.utils.GameSettings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import spdcoop.api.tutorial.TutorialPart;

/** Collects what every installed mod teaches, and asks new players whether they want to learn it. */
public final class Tutorials {
	private static final String KNOWN = "spdcoop_tutorial_topics", TIPS = "spdcoop_tips", TIPS_SEEN = "spdcoop_tips_seen";
	/** Between two words in a setting. */
	private static final String GAP = "|";
	private static List<TutorialPart> parts;
	/** The player has answered, or said "later", since the game was started. */
	private static boolean asked;

	private Tutorials() {}

	/** One for each mod that has something to teach, in order. A mod whose part does not work is left out. */
	public static List<TutorialPart> parts() {
		if (parts != null) return parts;
		List<TutorialPart> found = new ArrayList<>();
		for (EntrypointContainer<TutorialPart> c : FabricLoader.getInstance().getEntrypointContainers(TutorialPart.ENTRY, TutorialPart.class)) {
			try {
				found.add(c.getEntrypoint());
			} catch (RuntimeException | LinkageError e) {
				System.err.println("No tutorial from " + c.getProvider().getMetadata().getId() + ": " + e);
			}
		}
		found.sort(Comparator.comparingInt(TutorialPart::order));
		return parts = List.copyOf(found);
	}

	// ---- asking

	/** The mods that change how the game is played and have something this player has not been offered yet. */
	static List<TutorialPart> fresh(List<TutorialPart> parts, Collection<String> known) {
		return parts.stream().filter(p -> p.asks() && !known.containsAll(p.topics())).toList();
	}

	/** Called when the title screen opens. */
	public static void offer() {
		if (asked) return;
		List<TutorialPart> fresh = fresh(parts(), known(KNOWN));
		if (fresh.isEmpty()) return;
		StringBuilder text = new StringBuilder("Your mods change how the game is played:\n");
		for (TutorialPart p : fresh) text.append("\n_").append(p.name()).append(":_ ").append(p.news());
		text.append("\n\nThe tutorial shows you how, step by step, with your own controls. Your saved games are not touched.");
		ShatteredPixelDungeon.scene().addToFront(new WndOptions("Play The Tutorial?", text.toString(), "Play Tutorial", "Later", "Don't Ask Again") {
			@Override protected void onSelect(int index) {
				asked = true;
				if (index == 0) begin();
				if (index == 2) learnt();
			}

			@Override public void onBackPressed() {
				asked = true;
				super.onBackPressed();
			}
		});
	}

	/** Asks what to learn, if there is a choice, and opens the practice room. */
	public static void begin() {
		List<TutorialPart> alone = parts().stream().filter(p -> p.alone() != null).toList();
		if (alone.isEmpty() || parts().size() == 1) {
			begin((TutorialPart) null);
			return;
		}
		List<String> choices = new ArrayList<>(List.of("Everything"));
		for (TutorialPart p : alone) choices.add(p.alone() + " Only");
		ShatteredPixelDungeon.scene().addToFront(new WndOptions("What Do You Want To Learn?", "You can skip every lesson, and leave at any time.", choices.toArray(new String[0])) {
			@Override protected void onSelect(int index) { begin(index == 0 ? null : alone.get(index - 1)); }
		});
	}

	/** Only the lessons of the mod that has this part. */
	public static void begin(Class<? extends TutorialPart> only) { parts().stream().filter(only::isInstance).findFirst().ifPresent(Tutorials::begin); }

	private static void begin(TutorialPart only) {
		if (only == null) learnt();
		else remember(KNOWN, only.topics().stream());
		Practice.start(only);
	}

	/** Nobody is asked twice about the same things. */
	private static void learnt() { remember(KNOWN, parts().stream().flatMap(p -> p.topics().stream())); }

	// ---- tips

	public static boolean tips() { return GameSettings.getBoolean(TIPS, true); }

	/** Switching them on shows all of them again. */
	public static void tips(boolean on) {
		GameSettings.put(TIPS, on);
		if (on) GameSettings.put(TIPS_SEEN, "");
	}

	static boolean seen(String id) { return known(TIPS_SEEN).contains(id); }
	static void saw(String id) { remember(TIPS_SEEN, Stream.of(id)); }

	private static List<String> known(String setting) { return List.of(GameSettings.getString(setting, "", 4000).split("\\" + GAP)); }

	private static void remember(String setting, Stream<String> more) {
		List<String> all = Stream.concat(known(setting).stream(), more).filter(s -> !s.isEmpty()).distinct().toList();
		GameSettings.put(setting, String.join(GAP, all));
	}

	/** Not in a game, where starting the tutorial would leave it. */
	public static boolean canBegin() { return !(Game.scene() instanceof com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene) && !parts().isEmpty(); }
}
