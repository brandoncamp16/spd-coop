package spdcoop.api;

/**
 * The only way player input reaches the rules. Mouse, touch and controller all call this.
 * Solo play acts on it directly; multiplayer turns each call into a message.
 */
public interface HeroControl {
	/** Walks one step per call; each value is -1, 0 or 1. */
	void move(int dx, int dy);

	/** Attack pressed or released. Held means keep swinging, where the mode allows it. */
	void attack(boolean pressed);

	/** Picks an enemy by actor id, or -1 to clear it. */
	void target(int actorId);

	/** Uses the item the player has chosen to heal with, or the one that heals the hero best. */
	void heal();

	/** Shows everything that heals, to use one or to choose what {@link #heal} takes first. */
	default void healWheel() {}

	/** Takes the current ranged item in hand and aims it. */
	default void ranged() {}

	/**
	 * The same button while a throw is going on: throws what {@link #ranged} aims, or goes on throwing. False
	 * if there is nothing of the kind, so that the button may do something else.
	 */
	default boolean rangedAgain() { return false; }

	/** Shows everything that can be thrown or shot, to aim it or to choose what {@link #ranged} takes. */
	default void rangedWheel() {}

	/** An item from the ranged button is being aimed. */
	default boolean rangedAims() { return false; }

	/** False while an item is aimed that is not meant for enemies. */
	default boolean locksOn() { return true; }

	/** Uses the {@link ClassItem}, or takes it in hand if it has to be aimed. False if there is none. */
	default boolean classItem() { return false; }

	void attackMode(AttackMode mode);

	AttackMode attackMode();

	/** True while the real-time clock runs (on a floor, with real time switched on). */
	boolean realTime();

	/** Whether the view of another player is on the screen. */
	default boolean watching() { return false; }

	/** Goes to the view of the next player, or of the one before. */
	default void watchNext(int dir) {}

	/** Whether the Wait button does anything now. */
	default boolean canWait() { return true; }
}
