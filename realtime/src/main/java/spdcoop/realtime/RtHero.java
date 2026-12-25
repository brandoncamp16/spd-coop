package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import spdcoop.realtime.logic.AttackGate;
import spdcoop.realtime.logic.Beat;
import spdcoop.realtime.logic.Glance;
import spdcoop.realtime.logic.PressBuffer;
import spdcoop.realtime.logic.RestRegen;
import spdcoop.realtime.logic.TurnMeter;

/** Real-time state added to each hero by a mixin. */
public interface RtHero {
	/** When the hero may next swing. Walking waits for it only in a fight. */
	AttackGate spdcoop$weapon();
	/** Real time until which items, equipping and other actions keep the hero busy. */
	float spdcoop$bodyUntil();
	/** Keeps the hero busy until then, or longer if they already were. */
	void spdcoop$busyUntil(float real);
	/** Keeps this hero's actions on the beat. */
	Beat spdcoop$beat();
	/** The beat an idle hero's next action waits for, in rule time. */
	float spdcoop$waitsFor();
	void spdcoop$waitsFor(float world);
	/** When the hero's last action on the beat ended, in rule time. */
	float spdcoop$freeAt();
	void spdcoop$freeAt(float world);
	PressBuffer spdcoop$presses();
	RestRegen spdcoop$rest();
	/** This hero's own button and mode in a server room, or null in solo play. */
	HeroInput spdcoop$input();
	void spdcoop$input(HeroInput input);
	/**
	 * Away from the keyboard: nobody finds this hero, nothing hurts them and everyone walks through them.
	 * Only ever set in a network game.
	 */
	boolean spdcoop$afk();
	void spdcoop$afk(boolean away);
	/** The enemy the player last clicked or tapped, by actor id, or -1. */
	int spdcoop$tapped();
	void spdcoop$tapped(int id);
	/** The enemy the hero is fighting, or -1. The player starts a fight by striking first, and ends it by moving. */
	int spdcoop$current();
	void spdcoop$current(int id);
	int spdcoop$lastPos();
	void spdcoop$lastPos(int pos);
	float spdcoop$refreshAt();
	void spdcoop$refreshAt(float world);
	/** When the hero last looked who is in sight, and what there was to see. */
	Glance spdcoop$glance();
	/** What the player asked for last. Until it begins, being hit does not cancel it. */
	void spdcoop$asked(HeroAction action);
	/** How far along the hero's current turn is, for showing it. */
	TurnMeter spdcoop$turn();
	/** Original turns the hero's actions have taken that hunger has not counted yet. */
	float spdcoop$turns();
	void spdcoop$turns(float t);
	/** A new floor or a restarted clock: forget timers measured on the old clock. */
	void spdcoop$resetClocks();
	/** Runs the original attack code on a target already known to be in reach. */
	boolean spdcoop$swing(HeroAction.Attack action);
}
