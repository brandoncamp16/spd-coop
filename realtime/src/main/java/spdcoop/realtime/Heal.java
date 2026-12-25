package spdcoop.realtime;

import com.badlogic.gdx.Input;
import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Healing;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.food.PhantomMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfAquaticRejuvenation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfHoneyedHealing;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.input.GameAction;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import spdcoop.realtime.logic.HealChoice;
import spdcoop.realtime.mixin.WaterskinAccess;

/**
 * One button that uses what the player has chosen to heal with, or whatever heals the hero best. It only knows what the player knows: a potion that
 * has not been identified is left alone.
 */
public final class Heal {
	/** In the game's own list of keys, V to begin with. */
	public static final GameAction ACTION = new Key();
	public static final int DEFAULT_KEY = Input.Keys.V;
	/** Anything but water is used up whole, so it waits until this much of the hero's health is gone. */
	private static final float WORTH_IT = 0.25f;

	private Heal() {}

	private static final class Key extends GameAction {
		Key() { super("spdcoop_heal"); }
	}

	/** Puts the action in the game's list, after the game's own. */
	static void register() {
		GameAction first = SPDAction.NONE; // makes the game add its own before ours
		if (first == ACTION) throw new AssertionError();
	}

	/** What to do once the hero is free. */
	private static Consumer<Hero> wish = Heal::use;

	/** The button was pressed: now, or as soon as the hero is free. */
	public static void press() { wish(Heal::use); }

	/** Uses this item and no other, or whatever suits best when it is null. */
	public static void take(Item item) {
		wish(item == null ? h -> use(h, null) : h -> {
			if (h.belongings.contains(item) && heals(h, item) > 0) item.execute(h);
		});
	}

	private static void wish(Consumer<Hero> what) {
		wish = what;
		again();
	}

	/** Does what was last asked for, if the hero is free by now. */
	public static void again() {
		Hero h = Dungeon.hero;
		if (h == null || !h.isAlive()) return;
		if (h.ready || RealTime.replica != null) wish.accept(h); // the host waits by itself
		else if (RealTime.active()) QuickKeys.key(QuickKeys.HEAL, true);
	}

	/** Everything the hero carries that heals, as far as the player knows. */
	public static List<Item> known(Hero h) {
		List<Item> items = new ArrayList<>();
		for (Item i : h.belongings.backpack) if (heals(h, i) > 0) items.add(i);
		return items;
	}

	/** What the player wants used first, or null when they leave it to the button or have none left. */
	public static Item chosen(Hero h) {
		String name = Settings.quickHeal();
		if (name.isEmpty()) return null;
		for (Item i : known(h)) if (i.getClass().getName().equals(name)) return i;
		return null;
	}

	/** Makes this the item to use first, or leaves it to the button when it is null. */
	public static void choose(Item item) { Settings.quickHeal(item == null ? "" : item.getClass().getName()); }

	/** What the button would use, whether or not it is needed now. Null if there is nothing. */
	public static Item next(Hero h) {
		Item first = chosen(h);
		if (first != null) return first;
		List<Item> items = known(h);
		if (items.isEmpty()) return null;
		int missing = h.HT - h.HP;
		List<Item> sensible = sensible(h, items);
		return best(h, sensible.isEmpty() ? items : sensible, missing);
	}

	/** Uses the item the player has chosen, or else the best one, or says why not. Returns what was used, or null. */
	public static Item use(Hero h) { return use(h, chosen(h)); }

	private static Item use(Hero h, Item first) {
		int missing = h.HT - h.HP;
		if (missing <= 0) {
			GLog.i("You are not hurt.");
			return null;
		}
		List<Item> items = first == null ? known(h) : List.of(first);
		if (items.isEmpty()) {
			GLog.w("You have nothing you know of that heals.");
			return null;
		}
		items = sensible(h, items);
		if (items.isEmpty()) {
			GLog.i(scratch(h) ? "You are not hurt enough to use anything up." : "You are healing already.");
			return null;
		}
		Item best = best(h, items, missing);
		best.execute(h);
		return best;
	}

	private static boolean scratch(Hero h) { return h.HT - h.HP < h.HT * WORTH_IT; }

	/** Without those that would be wasted now. */
	private static List<Item> sensible(Hero h, List<Item> items) {
		boolean healing = h.buff(Healing.class) != null, scratch = scratch(h);
		List<Item> out = new ArrayList<>(items);
		out.removeIf(i -> !(i instanceof Waterskin) && (scratch || healing && !(i instanceof PhantomMeat)));
		return out;
	}

	private static Item best(Hero h, List<Item> items, int missing) {
		int[] amounts = new int[items.size()];
		for (int i = 0; i < amounts.length; i++) amounts[i] = heals(h, items.get(i));
		return items.get(HealChoice.pick(amounts, missing));
	}

	/** How much health using this gives back, 0 if none or if the player cannot know. */
	private static int heals(Hero h, Item i) {
		if (h.belongings.lostInventory() && !i.keptThroughLostInventory()) return 0;
		if (i instanceof Waterskin w) return Math.round(((WaterskinAccess) w).spdcoop$volume() * h.HT * 0.05f);
		if (i instanceof PhantomMeat) return h.HT / 4;
		if (Dungeon.isChallenged(Challenges.NO_HEALING)) return 0; // these would poison
		if (i instanceof PotionOfHealing p) return p.isKnown() ? potion(h) : 0;
		if (i instanceof ElixirOfHoneyedHealing) return potion(h);
		if (i instanceof ElixirOfAquaticRejuvenation) return Dungeon.level.water[h.pos] ? h.HT * 3 / 2 : 0; // only works in water
		return 0;
	}

	private static int potion(Hero h) { return (int) (0.8f * h.HT + 14); }
}
