package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.noosa.NinePatch;
import spdcoop.api.HeroControls;
import spdcoop.realtime.Heal;

/** What the healing button takes next, by the hero's portrait. It pulses red when the hero is in need of it. */
public final class HealBox extends QuickBox {
	/** The game's own warnings begin at this part of the health too. */
	private static final float LOW = 0.334f;
	private float pulse;

	public HealBox(StatusPane status, InventoryPane pane) { super(status, pane, 0, small()); }

	/** The small cross that stands for healing. */
	public static Image plus() {
		int icon = ItemSpriteSheet.Icons.POTION_HEALING;
		Image i = new Image(ItemSpriteSheet.Icons.getTex(icon));
		i.frame(ItemSpriteSheet.Icons.getFrame(icon));
		i.scale.set(2);
		return i;
	}

	private static Image small() {
		Image i = plus();
		i.scale.set(1);
		return i;
	}

	@Override Item next(Hero h) { return Heal.next(h); }

	@Override
	void paint(Hero h, NinePatch back) {
		boolean low = h.HP < h.HT * LOW;
		pulse = low ? pulse + Game.elapsed * 4 : 0;
		if (low) back.tint(0.9f, 0.1f, 0.1f, 0.3f + 0.3f * (float) Math.sin(pulse));
		else back.resetColor();
	}

	@Override void wheel() { HeroControls.get().healWheel(); }
	@Override protected void onClick() { HeroControls.get().heal(); }
	@Override protected String hoverText() { return shown() == null ? "Nothing That Heals" : "Heal: " + Messages.titleCase(shown().name()); }
}
