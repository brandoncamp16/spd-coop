package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant;
import com.watabou.noosa.audio.Sample;

/**
 * Says what was put down, or lands after it was thrown, as a sound of a name the game does not know. The game plays nothing for it, and a
 * host passes it on to whoever sees the hero, like any other sound. The enhanced audio mod listens for it.
 */
public final class DropSound {
	public static final String PREFIX = "spdcoop_drop_";

	private DropSound() {}

	/** Bows, darts and the mage's staff are weapons to the game too. */
	public static String of(Item item) {
		if (item instanceof Scroll) return PREFIX + "scroll";
		if (item instanceof Potion) return PREFIX + "potion";
		if (item instanceof Plant.Seed) return PREFIX + "seed";
		if (item instanceof Weapon || item instanceof Wand) return PREFIX + "metal";
		return PREFIX + "thud";
	}

	public static void dropped(Item item) { Sample.INSTANCE.play(of(item)); }
}
