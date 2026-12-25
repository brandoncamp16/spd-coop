package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.watabou.utils.GameSettings;
import spdcoop.api.AttackMode;
import spdcoop.api.Difficulty;
import spdcoop.api.TurnView;
import spdcoop.realtime.logic.LogFade;

/** Player choices for real-time play, stored with the game's own settings. */
public final class Settings {
	private static final String REAL_TIME = "spdcoop_real_time";
	private static final String ATTACK_MODE = "spdcoop_attack_mode";
	private static final String DIFFICULTY = "spdcoop_difficulty";
	private static final String PAUSE_IN_MENUS = "spdcoop_pause_in_menus";
	private static final String TURN_CIRCLE = "spdcoop_turn_circle";
	/** From before there was a choice of three. Off then is off now. */
	private static final String TURN_TRACK = "spdcoop_turn_track";
	private static final String TURN_VIEW = "spdcoop_turn_view";
	private static final String LOG_LINES = "spdcoop_log_lines";
	private static final String QUICK_HEAL = "spdcoop_quick_heal";
	private static final String RANGED = "spdcoop_ranged_item";
	private static final String TIMER_OPACITY = "spdcoop_timer_opacity";

	private Settings() {}

	public static boolean realTime() { return GameSettings.getBoolean(REAL_TIME, true); }
	public static void realTime(boolean on) { GameSettings.put(REAL_TIME, on); }

	/** Auto by default. There once was a third one, Off; whoever had that did not want to swing by themselves either. */
	public static AttackMode attackMode() {
		String saved = GameSettings.getString(ATTACK_MODE, AttackMode.AUTO.name());
		return saved.equals(AttackMode.MANUAL.name()) || saved.equals("OFF") ? AttackMode.MANUAL : AttackMode.AUTO;
	}

	public static void attackMode(AttackMode mode) { GameSettings.put(ATTACK_MODE, mode.name()); }

	public static AttackMode nextAttackMode() {
		AttackMode next = attackMode() == AttackMode.AUTO ? AttackMode.MANUAL : AttackMode.AUTO;
		attackMode(next);
		return next;
	}

	/** This saved game's difficulty. A game from before the choice existed uses the last one picked. */
	public static Difficulty difficulty() {
		return read(difficultyKey(), chosenDifficulty());
	}

	/** Changes the current game, and what the next new game starts with. */
	public static void difficulty(Difficulty d) {
		chooseDifficulty(d);
		newGame();
	}

	/** What the next new game starts with. Normal by default. */
	public static Difficulty chosenDifficulty() { return read(DIFFICULTY, Difficulty.NORMAL); }
	public static void chooseDifficulty(Difficulty d) { GameSettings.put(DIFFICULTY, d.name()); }

	/** A new game begins in the current slot: it keeps what was picked for it. */
	public static void newGame() {
		GameSettings.put(difficultyKey(), chosenDifficulty().name());
	}

	private record Slot(int number, String key) {}
	private static Slot slot = new Slot(-1, DIFFICULTY + "_-1");

	/** Where the current game's own difficulty is kept. It is asked for many times each frame, so it is only put together once. */
	private static String difficultyKey() {
		Slot s = slot;
		if (s.number != GamesInProgress.curSlot) slot = s = new Slot(GamesInProgress.curSlot, DIFFICULTY + "_" + GamesInProgress.curSlot);
		return s.key;
	}

	private static Difficulty read(String key, Difficulty otherwise) {
		try {
			return Difficulty.valueOf(GameSettings.getString(key, otherwise.name()));
		} catch (IllegalArgumentException e) {
			return otherwise;
		}
	}

	/** Solo only: stop the clock while a window such as the bag is open. */
	public static boolean pauseInMenus() { return GameSettings.getBoolean(PAUSE_IN_MENUS, true); }
	public static void pauseInMenus(boolean on) { GameSettings.put(PAUSE_IN_MENUS, on); }

	/** The turns of a fight fill a circle over the hero, and not a bar. */
	public static boolean turnCircle() { return GameSettings.getBoolean(TURN_CIRCLE, false); }
	public static void turnCircle(boolean on) { GameSettings.put(TURN_CIRCLE, on); }

	/** How solid the bar or circle by the hero is, in percent. */
	public static int timerOpacity() { return GameSettings.getInt(TIMER_OPACITY, 90, 10, 100); }
	public static void timerOpacity(int percent) { GameSettings.put(TIMER_OPACITY, percent); }

	/** How everyone's moves in a fight show. A list by default. */
	public static TurnView turnView() {
		TurnView otherwise = GameSettings.getBoolean(TURN_TRACK, true) ? TurnView.TEXT : TurnView.NONE;
		try {
			return TurnView.valueOf(GameSettings.getString(TURN_VIEW, otherwise.name()));
		} catch (IllegalArgumentException e) {
			return otherwise;
		}
	}

	public static void turnView(TurnView v) { GameSettings.put(TURN_VIEW, v.name()); }

	/** How many messages above the newest stay before they fade out. */
	public static int logLines() { return GameSettings.getInt(LOG_LINES, LogFade.USUAL, LogFade.LEAST, LogFade.MOST); }
	public static void logLines(int count) { GameSettings.put(LOG_LINES, count); }

	/** The class of the item the healing button uses first, or "" for whatever suits best. */
	public static String quickHeal() { return GameSettings.getString(QUICK_HEAL, ""); }
	public static void quickHeal(String item) { GameSettings.put(QUICK_HEAL, item); }

	/** The class of the item the ranged button takes, or "" if the player has never chosen one. */
	public static String ranged() { return GameSettings.getString(RANGED, ""); }
	public static void ranged(String item) { GameSettings.put(RANGED, item); }
}
