package spdcoop.dropamount;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Berry;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import java.util.List;
import spdcoop.api.Buttons;
import spdcoop.api.Buttons.What;
import spdcoop.api.tutorial.GuidePage;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Room;
import spdcoop.api.tutorial.TutorialPart;

/** Teaches how to drop a part of a stack. */
public final class DropTutorial implements TutorialPart {
	@Override public String name() { return "Drop Amount"; }
	@Override public String news() { return "Dropping a stack asks how many."; }
	@Override public int order() { return 50; }

	@Override
	public List<Lesson> lessons() {
		return List.of(new Lesson(95, "dropamount", "Dropping A Part") {
			@Override
			public String text() {
				return "You were given five berries. Open the inventory with " + Buttons.name(What.INVENTORY, Buttons.key(SPDAction.INVENTORY)) + ", look at them and choose _DROP_. Drop some, and keep the rest.";
			}

			@Override public void begin(Room room) { room.give(new Berry().quantity(5)); }

			@Override
			public void frame(Room room) {
				if (Dungeon.hero.belongings.getItem(Berry.class) == null && !dropped()) room.give(new Berry().quantity(5)); // eaten
			}

			private boolean dropped() {
				for (Heap h : Dungeon.level.heaps.valueList()) for (Item i : h.items) if (i instanceof Berry) return true;
				return false;
			}

			@Override public boolean done(Room room) { return dropped() && Dungeon.hero.belongings.getItem(Berry.class) != null; }
		});
	}

	@Override
	public List<GuidePage> pages() {
		return List.of(new GuidePage("Dropping A Part", ItemSpriteSheet.BERRY, () -> "When you drop a stack, you are asked how many. That way you can share potions, food and darts with your friends."));
	}
}
