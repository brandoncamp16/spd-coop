package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import spdcoop.api.HeroControls;
import spdcoop.realtime.Ranged;

/** What the ranged button takes in hand, next to the quickslots. */
public final class RangedBox extends QuickBox {
	public RangedBox(StatusPane status, InventoryPane pane) { super(status, pane, 1, Icons.TARGET.get()); }

	@Override Item next(Hero h) { return Ranged.next(h); }
	@Override void wheel() { HeroControls.get().rangedWheel(); }
	@Override protected void onClick() { if (!HeroControls.get().rangedAgain()) HeroControls.get().ranged(); }
	@Override protected String hoverText() { return shown() == null ? "Nothing To Throw" : "Ranged: " + Messages.titleCase(shown().name()); }
}
