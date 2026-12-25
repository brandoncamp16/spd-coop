package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import spdcoop.api.Buttons;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Room;
import spdcoop.api.tutorial.Tip;
import spdcoop.api.tutorial.TutorialPart;

/** Teaches how to play together, with bots for friends: {@link CoopLessons}. If they cannot be had, there is still something to read. */
public final class CoopTutorial implements TutorialPart {
	@Override public String name() { return "Co-op Multiplayer"; }
	@Override public String news() { return "Up to five players share one run, from the first floor to the Amulet."; }
	@Override public int order() { return 30; }
	@Override public boolean asks() { return true; }
	@Override public List<String> topics() { return List.of("coop-bots"); }
	@Override public String alone() { return "Co-op"; }
	@Override public void begins() { CoopLessons.reset(); }
	/** Before the player's own things are read again. */
	@Override
	public void ends() {
		NetGame.leave();
		HostProcess.stop();
	}

	private static String joining() {
		return "Choose _Multiplayer_ on the title screen. One player opens a game under _Host_ and tells the others the address and the password, and they enter them under _Join_.\n\n"
				+ "Everyone waits together until the first player starts the game. Friends can also come later. The connection is not encrypted, so use a network you trust.";
	}

	private static String together() {
		return "_Experience:_ whoever defeats an enemy gets all of it, and everyone else on the floor gets half.\n\n"
				+ "_Loot:_ there is more of it the more you are, but what lies on the floor belongs to whoever picks it up.\n\n"
				+ "_Falling:_ a hero without health falls and can be helped up by a friend in time. After that they come back without their backpack, which lies where they fell.\n\n"
				+ "_Away:_ with no enemy near, the _Wait_ button makes you AFK. Nothing can hurt you until you move again.\n\n"
				+ "_Chat:_ press the _" + Buttons.key(ChatKey.ACTION) + "_ key on the keyboard to write to the others.";
	}

	@Override
	public List<Lesson> lessons() {
		List<Lesson> all = new ArrayList<>(CoopLessons.all());
		all.add(new Text(110, "coop-read-joining", "Hosting And Joining", CoopTutorial::joining));
		all.add(new Text(111, "coop-read-together", "Playing Together", CoopTutorial::together));
		return all;
	}

	/** Instead of the bots, if they did not come. */
	private static final class Text extends Lesson {
		private final Supplier<String> words;

		Text(int order, String id, String title, Supplier<String> words) {
			super(order, id, title);
			this.words = words;
		}

		@Override public boolean offered() { return CoopLessons.broken(); }
		@Override public String text() { return words.get(); }
		@Override public boolean reads() { return true; }
		@Override public boolean done(Room room) { return false; }
	}

	@Override
	public List<GuidePage> pages() {
		return List.of(new GuidePage("Hosting And Joining", ItemSpriteSheet.BEACON, CoopTutorial::joining), new GuidePage("Playing Together", ItemSpriteSheet.ANKH, CoopTutorial::together));
	}

	@Override
	public List<Tip> tips() {
		return List.of(new Tip("coop-loot", NetGame::active, () -> "How loot, falling and being away work with friends is in the journal's Guide."));
	}
}
