package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.ThrowingKnife;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import java.util.List;
import spdcoop.api.AttackMode;
import spdcoop.api.Buttons;
import spdcoop.api.Buttons.What;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Room;
import spdcoop.api.tutorial.Tip;
import spdcoop.api.tutorial.TutorialPart;

/** Teaches the clock, the two ways to attack, and the buttons for healing and throwing. */
public final class RealTimeTutorial implements TutorialPart {
	private AttackMode mode;
	private String heal, ranged;

	@Override public String name() { return "Real Time Combat"; }
	@Override public String news() { return "The dungeon no longer waits for you. After your first blow your weapon swings by itself, and healing and throwing have their own buttons."; }
	@Override public int order() { return 10; }
	@Override public boolean asks() { return true; }
	@Override public List<String> topics() { return List.of("realtime"); }

	/** What is chosen in the practice room is not meant for the player's own games. */
	@Override
	public void begins() {
		mode = Settings.attackMode();
		heal = Settings.quickHeal();
		ranged = Settings.ranged();
	}

	@Override
	public void ends() {
		Settings.attackMode(mode);
		Settings.quickHeal(heal);
		Settings.ranged(ranged);
	}

	private static String modeKey() { return Buttons.press(What.MODE, "F6"); }
	private static String healKey() { return Buttons.name(What.HEAL, Buttons.key(Heal.ACTION)); }
	private static String rangedKey() { return Buttons.name(What.RANGED, Buttons.key(Ranged.ACTION)); }
	private static String attack() { return Buttons.onPad() ? "press " + Buttons.name(What.ATTACK, "") : "click on it"; }

	private static int steps(Char c) { return Dungeon.level.distance(Dungeon.hero.pos, c.pos); }

	@Override
	public List<Lesson> lessons() { return List.of(new Walk(), new Fight(), new Modes(), new Healing(), new Throwing()); }

	private static final class Walk extends Lesson {
		private int from, steps;
		Walk() { super(20, "realtime-walk", "Time Goes On"); }

		@Override public boolean offered() { return Settings.realTime(); }
		@Override public String text() { return "Walk around with " + Buttons.moving() + ". Everything else moves at the same time, even while you stand still."; }

		@Override
		public void begin(Room room) {
			from = Dungeon.hero.pos;
			steps = 0;
		}

		@Override
		public void frame(Room room) {
			if (Dungeon.hero.pos != from) steps++;
			from = Dungeon.hero.pos;
		}

		@Override public boolean done(Room room) { return steps >= 5; }
	}

	private static final class Fight extends Lesson {
		private Char rat;
		Fight() { super(30, "realtime-fight", "Fighting"); }

		@Override public boolean offered() { return Settings.realTime(); }
		@Override public String text() { return "When the rat is beside you, " + attack() + ". In _Auto_ you only strike the first blow. After that your weapon swings by itself for as long as the rat is in reach."; }

		@Override
		public void begin(Room room) {
			Settings.attackMode(AttackMode.AUTO);
			rat = room.rat(5, 12, false);
		}

		@Override public boolean done(Room room) { return !rat.isAlive(); }
	}

	private static final class Modes extends Lesson {
		private static final int HITS = 3;
		private Char rat;
		private int health, hits;
		Modes() { super(40, "realtime-modes", "Auto And Manual"); }

		@Override public boolean offered() { return Settings.realTime(); }

		@Override
		public String text() {
			if (Settings.attackMode() != AttackMode.MANUAL) return "To decide about every blow yourself, switch to _Manual_: " + modeKey() + (Buttons.onPad() ? "." : ", or click on the _Auto_ button.");
			return "Now nothing happens until you " + attack() + ". Hit the rat: " + hits + " / " + HITS;
		}

		@Override
		public void begin(Room room) {
			Settings.attackMode(AttackMode.AUTO);
			rat = room.rat(2, 500, true);
			health = rat.HP;
			hits = 0;
		}

		@Override
		public void frame(Room room) {
			if (rat.HP < health && Settings.attackMode() == AttackMode.MANUAL) hits++;
			health = rat.HP;
		}

		@Override public boolean done(Room room) { return hits >= HITS; }
		@Override public void end() { Settings.attackMode(AttackMode.AUTO); }
	}

	private static final class Healing extends Lesson {
		Healing() { super(60, "realtime-heal", "Healing"); }

		@Override
		public String text() {
			return "You are hurt, and you have a healing potion. Tap " + healKey() + " to use what heals you best. Hold it to see everything that heals and choose for yourself.";
		}

		@Override
		public void begin(Room room) {
			Dungeon.hero.HP = Math.max(1, Dungeon.hero.HT / 4);
			frame(room);
		}

		@Override
		public void frame(Room room) {
			if (Dungeon.hero.belongings.getItem(PotionOfHealing.class) == null && !healed()) room.give(new PotionOfHealing());
		}

		private static boolean healed() { return Dungeon.hero.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Healing.class) != null || Dungeon.hero.HP > Dungeon.hero.HT / 2; }

		@Override public boolean done(Room room) { return healed(); }
		@Override public void end() { if (Dungeon.hero != null && !healed()) Dungeon.hero.HP = Dungeon.hero.HT; } // it was skipped
	}

	private static final class Throwing extends Lesson {
		private Char rat;
		private int health;
		private boolean hit;
		Throwing() { super(70, "realtime-ranged", "Throwing And Shooting"); }

		@Override
		public String text() {
			if (steps(rat) < 2) return "Step back from the rat first.";
			return "Tap " + rangedKey() + " to take your knives in hand and lock on to the rat. " + (Buttons.onPad() ? "Press it again" : "Press it again, or click on the rat,")
					+ " to throw. Hold it to choose something else to throw or shoot.";
		}

		@Override
		public void begin(Room room) {
			rat = room.rat(4, 500, true);
			health = rat.HP;
			hit = false;
		}

		@Override
		public void frame(Room room) {
			if (Dungeon.hero.belongings.getItem(ThrowingKnife.class) == null) room.give(new ThrowingKnife().quantity(3));
			if (rat.HP < health && steps(rat) >= 2) hit = true;
			health = rat.HP;
		}

		@Override public boolean done(Room room) { return hit; }
	}

	@Override
	public List<GuidePage> pages() {
		return List.of(
				new GuidePage("Real Time", ItemSpriteSheet.ARTIFACT_HOURGLASS, () -> "The dungeon runs on a clock. What took a turn before takes about a second now, for you and for everyone else, whether you do something or not.\n\n"
						+ "While a window such as the bag is open, time stands still when you play alone. You can change that, or switch real time off, in the _Gameplay Settings_."),
				new GuidePage("Auto And Manual", ItemSpriteSheet.SHORTSWORD, () -> "In _Auto_ you strike the first blow, and then your weapon swings by itself while that enemy is in reach. In _Manual_ it only does when you " + attack().replace("click on it", "click on an enemy")
						+ ". To switch, " + modeKey() + ".\n\nThe bar on the _Auto_ button fills until you can strike again. Items and abilities are always up to you."),
				new GuidePage("Reading A Fight", ItemSpriteSheet.SOMETHING, () -> "The list beside the dungeon shows who acts next, and the bar over your hero how long your own move takes. "
						+ "Step away just before a slow enemy strikes and it misses.\n\nHow both of them look is up to you, in the _Gameplay Settings_."),
				new GuidePage("Quick Heal", ItemSpriteSheet.POTION_CRIMSON, () -> "Tap " + healKey() + " to use what heals you best, without opening the bag. Hold it for a wheel with everything you know that heals. "
						+ "There you can also set what is to be used first."),
				new GuidePage("Throwing And Shooting", ItemSpriteSheet.THROWING_KNIFE, () -> "Tap " + rangedKey() + " to take your ranged item in hand. It locks on to an enemy, and the next press throws. Keep pressing to go on throwing at the same one.\n\n"
						+ "Hold it for a wheel with everything you can throw or shoot. There you can also set which one to take."),
				new GuidePage("Junk", ItemSpriteSheet.GOLD, () -> "Open an item and choose _JUNK_ to mark it with a coin. It goes to the end of the bag, and shopkeepers buy everything marked at once with _Sell All Junk_."));
	}

	@Override
	public List<Tip> tips() {
		return List.of(
				new Tip("realtime-fight", () -> RealTime.active() && enemyNear(), () -> "To strike, " + attack().replace("click on it", "click on the enemy") + "."
						+ (Settings.attackMode() == AttackMode.AUTO ? " After that your weapon swings by itself." : "")),
				new Tip("realtime-heal", () -> Dungeon.hero.HP < Dungeon.hero.HT / 3 && !Heal.known(Dungeon.hero).isEmpty(), () -> "Tap " + healKey() + " to heal, or hold it to choose how."),
				new Tip("realtime-ranged", () -> Dungeon.hero.visibleEnemies() > 0 && !enemyNear() && Ranged.next(Dungeon.hero) != null,
						() -> "Tap " + rangedKey() + " to throw or shoot, or hold it to choose what."),
				new Tip("realtime-modes", () -> RealTime.active() && enemyNear(), () -> "To switch between Auto and Manual attacks, " + modeKey() + "."));
	}

	private static boolean enemyNear() {
		Hero h = Dungeon.hero;
		for (int i = 0; i < h.visibleEnemies(); i++) if (Dungeon.level.adjacent(h.pos, h.visibleEnemy(i).pos)) return true;
		return false;
	}
}
