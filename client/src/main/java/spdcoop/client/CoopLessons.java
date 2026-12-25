package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.Game;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.function.IntFunction;
import spdcoop.api.Buttons;
import spdcoop.api.Buttons.What;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Room;
import spdcoop.base.tutorial.Practice;
import spdcoop.server.practice.Director;
import spdcoop.server.ws.WsConnection;

/**
 * Playing together, shown by two bots. They are players of a real game that this window hosts for itself, so all that
 * happens is what happens with friends. What they do is decided there, by the {@link Director}; here is what to say
 * about it, and when to go on.
 */
final class CoopLessons {
	/** Whether there are bots to learn from: not known yet, no because the player did not want to, or no because it did not work. */
	private enum Stage { OPEN, LEFT, BROKEN }

	private static Stage stage = Stage.OPEN;
	/** What the host said last: the scene, how far it is, and the last one that ended. Written by the thread that reads it. */
	private static volatile String playing = "", ended = "";
	private static volatile int step;

	private CoopLessons() {}

	/** The tutorial begins. */
	static void reset() {
		stage = Stage.OPEN;
		playing = ended = "";
		step = 0;
	}

	/** Whether the bots could not be had, and there is only something to read. */
	static boolean broken() { return stage == Stage.BROKEN; }

	private static void heard(String line) {
		if (line.startsWith(Director.DONE)) {
			ended = line.substring(Director.DONE.length()).trim();
		} else if (line.startsWith(Director.STEP)) {
			String[] of = line.substring(Director.STEP.length()).trim().split(" ");
			step = Integer.parseInt(of[1]);
			playing = of[0];
		}
	}

	static List<Lesson> all() {
		return List.of(new Waiting(), new Friends(),
				new Scene(102, "coop-experience", "Shared Experience", Director.EXPERIENCE, step -> switch (step) {
					case 1 -> "Tobin takes this rat. Watch the yellow bar below his health, and your own.";
					case 2 -> "Tobin defeated it, so he gets _all_ of its experience. You were on the same floor, so you get _half_.";
					case 3 -> "This one is yours. Defeat the rat: " + strike() + ".";
					default -> "Now you got all of it, and the bots half each. Nobody loses anything by letting a friend strike last.";
				}),
				new Scene(103, "coop-loot", "Loot", Director.LOOT, step -> switch (step) {
					case 1 -> "There is more to find the more you are, but everything lies there only _once_. Mira goes for the potion.";
					case 2 -> "Mira has it now, and it is gone for everyone else. What is still there belongs to whoever takes it first.";
					case 5 -> "You were faster! Now it is yours, and gone for everyone else.";
					case 3 -> "To give something away, drop it. Mira left a healing potion for you: walk onto it.";
					default -> "Share what your friends need more than you do.";
				}),
				new Scene(104, "coop-helping", "Helping A Friend Up", Director.HELPING, step -> switch (step) {
					case 1 -> "Tobin is hurt, and that rat is too strong for him.";
					case 2 -> Dungeon.level != null && Dungeon.level.mobs.isEmpty() ? "Now walk onto Tobin to help him up." : "Tobin has fallen. A friend can help him up once the room is clear, so defeat the rat first.";
					default -> "Tobin is back, with a little health and all of his things.";
				}),
				new Scene(105, "coop-fallen", "When You Fall", Director.FALLEN, step -> switch (step) {
					case 1 -> "Now it is your turn to fall. This rat is too strong for you. Nothing is lost here.";
					case 2 -> "While you lie there you see what your friends see. " + (Buttons.onPad() ? "Go from one to the next with _L2_ and _R2_." : "Go from one to the next with the arrows beside the name.");
					case 3 -> "Mira clears the room and comes to help you up. If nobody can, you get up at the stairs, but your backpack stays where you fell.";
					default -> "You are back on your feet.";
				}),
				new Scene(106, "coop-away", "Being Away", Director.AWAY, step -> switch (step) {
					case 1 -> "Mira has to answer the door, so she is _AFK_: away from the keyboard. No enemy can see or hurt her, but she gets no experience either.";
					case 2 -> "Now you: with no enemy near, " + waiting() + ".";
					default -> "You are away. Take a step to come back.";
				}),
				new Chat());
	}

	private static String strike() { return Buttons.onPad() ? "go up to it and press " + Buttons.name(What.ATTACK, "") : "click on it"; }

	private static String waiting() {
		return Buttons.onPad() ? "open the inventory with " + Buttons.name(What.INVENTORY, "") + " and press " + Buttons.name(What.WAIT, "") : "press " + Buttons.name(What.WAIT, Buttons.key(SPDAction.WAIT_OR_PICKUP)) + " or click on the _Wait_ button";
	}

	/** The lobby, with everything that comes before it. */
	private static final class Waiting extends Lesson {
		private Arrival arrival;

		Waiting() { super(100, "coop-joining", "Waiting For Players"); }

		@Override public String text() { return "Everyone waits here until all are ready. You came first, so you start the game."; }

		@Override
		public void begin(Room room) {
			arrival = null;
			GameScene.show(new WndOptions("Playing Together", "To play with friends, choose _Multiplayer_ on the title screen. One of you opens a game under _Host_ and tells the others the address and the password. They enter them under _Join_.\n\n"
					+ "Here two bots take the place of your friends and show you how it goes.", "Meet The Bots", "Skip This Part") {
				private boolean chosen;
				@Override protected void onSelect(int index) {
					chosen = true;
					if (index == 0) meet();
					else leave();
				}
				@Override public void onBackPressed() {
					super.onBackPressed();
					if (!chosen) leave();
				}
			});
		}

		private void meet() {
			byte[] b = new byte[16];
			new SecureRandom().nextBytes(b);
			String secret = HexFormat.of().formatHex(b);
			arrival = new Arrival(() -> WsConnection.connect("127.0.0.1", HostProcess.practice(secret, CoopLessons::heard), 10_000), WndMultiplayer.name(), secret, HeroClass.ROGUE,
					List.of("This is the lobby. Friends come in here, and everyone can write.", "When all are ready, press Start Game."), secret);
			ShatteredPixelDungeon.scene().addToFront(new WndConnecting("Fetching the bots...", arrival, null, null));
		}

		@Override
		public void frame(Room room) {
			if (arrival == null || !arrival.gaveUp()) return;
			boolean broke = arrival.problem() != null;
			arrival = null;
			if (broke) stage = Stage.BROKEN;
			else stage = Stage.LEFT;
			Practice.skip();
		}

		private static void leave() {
			stage = Stage.LEFT;
			Practice.skip();
		}

		@Override public boolean done(Room room) { return NetGame.active(); }

		/** Skipped from the menu in the middle of it. */
		@Override
		public void end() {
			if (NetGame.active()) return;
			if (arrival != null) arrival.giveUp();
			if (stage == Stage.OPEN) stage = Stage.LEFT;
		}
	}

	/** Something the bots show. It is over when the host says so. */
	private static class Scene extends Lesson {
		private final String scene;
		private final IntFunction<String> words;

		Scene(int order, String id, String title, String scene, IntFunction<String> words) {
			super(order, id, title);
			this.scene = scene;
			this.words = words;
		}

		@Override public boolean offered() { return stage == Stage.OPEN; }
		@Override public boolean elsewhere() { return NetGame.active(); }
		int step() { return playing.equals(scene) ? step : 1; }
		@Override public String text() { return words.apply(step()); }

		@Override
		public void begin(Room room) {
			ended = "";
			HostProcess.scene(scene);
		}

		@Override public boolean done(Room room) { return ended.equals(scene); }
	}

	/** The bots only walk about. The player looks at one of them. */
	private static final class Friends extends Scene {
		private boolean watched;

		Friends() { super(101, "coop-friends", "Your Friends", Director.FRIENDS, step -> ""); }

		@Override
		public String text() {
			if (NetGame.watching()) return "This is what your friend sees. Take a step, or close the bar with the name, to come back to your own hero.";
			return "Your friends are at the left, with their health and experience. The arrow points to where they are. "
					+ (Buttons.onPad() ? "Move the cursor onto a portrait with the " + Buttons.name(What.CURSOR, "") + " and press " + Buttons.name(What.SELECT, "") : "Click on a portrait") + " to see through their eyes.";
		}

		@Override
		public void begin(Room room) {
			super.begin(room);
			watched = false;
		}

		@Override public void frame(Room room) { watched |= NetGame.watching(); }
		@Override public boolean done(Room room) { return watched && !NetGame.watching(); }
	}

	/** With a controller nobody has to answer: writing with it takes a while. */
	private static final class Chat extends Scene {
		private static final float READING = 9;
		private float seconds;

		Chat() { super(107, "coop-chat", "Chat", Director.CHAT, step -> ""); }

		@Override
		public String text() {
			if (step() > 1) return "What everyone writes shows at the bottom, and the chat keeps it to read later.";
			return "Tobin wrote something, at the bottom of the screen. " + (!Buttons.onPad() ? "Answer him: press _" + Buttons.key(ChatKey.ACTION) + "_, write something and press _Enter_."
					: Buttons.pad.apply(Buttons.What.CHAT).isEmpty() ? "To answer, choose the scroll below the portraits with the cursor stick."
					: "To answer, " + Buttons.press(Buttons.What.CHAT, "") + " and write something.");
		}

		@Override
		public void begin(Room room) {
			super.begin(room);
			seconds = 0;
		}

		@Override public void frame(Room room) { if (!GameScene.showingWindow()) seconds += Game.elapsed; }
		@Override public boolean done(Room room) { return super.done(room) || Buttons.onPad() && seconds > READING; }
	}
}
