package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.watabou.noosa.BitmapText;
import com.watabou.noosa.Image;
import com.watabou.noosa.NinePatch;
import java.util.Objects;
import spdcoop.realtime.mixin.QuickSlotButtonAccess;

/** A box between the hero's portrait and the quickslots with the item that a button takes next, and how many there are. */
abstract class QuickBox extends Button {
	private static final float WIDTH = 22, HEIGHT = 17, FADED = 0.4f, GAP = 2;
	private static final int BOXES = 2;

	/** Where the boxes begin while they are above the portrait's bars, next to the messages, or else far off. */
	static float beside = Float.MAX_VALUE;

	private final StatusPane status;
	private final InventoryPane pane;
	private final int place;
	private final Image none;
	private NinePatch back;
	private ItemSprite sprite;
	private BitmapText count;
	private Item shown;
	private int image = -1;
	private String many;

	/**
	 * @param pane the inventory at the bottom, or null on the smaller screens
	 * @param place 0 for the one next to the portrait, 1 for the one next to the quickslots
	 * @param none shown while there is no item
	 */
	QuickBox(StatusPane status, InventoryPane pane, int place, Image none) {
		this.status = status;
		this.pane = pane;
		this.place = place;
		add(this.none = none);
		none.alpha(FADED); // an item is as solid as in a quickslot
	}

	@Override
	protected void createChildren() {
		super.createChildren();
		add(back = Chrome.get(Chrome.Type.GREY_BUTTON_TR));
		add(sprite = new ItemSprite());
		add(count = new BitmapText(PixelScene.pixelFont));
	}

	@Override
	protected void layout() {
		super.layout();
		back.x = x;
		back.y = y;
		back.size(width, height);
		middle(sprite);
		middle(none);
		count.measure();
		count.x = x + 2;
		count.y = y + 1;
		PixelScene.align(count);
	}

	private void middle(Image i) {
		i.x = x + (width - i.width()) / 2;
		i.y = y + (height - i.height()) / 2;
		PixelScene.align(i);
	}

	/** What the button takes next, or null. */
	abstract Item next(Hero h);
	/** Colours the box itself. */
	void paint(Hero h, NinePatch back) {}

	@Override
	public void update() {
		super.update();
		Hero h = Dungeon.hero;
		visible = active = h != null && h.isAlive();
		if (!visible) return;
		place();
		Item now = next(h);
		String text = now == null ? null : now.status();
		int looks = now == null ? -1 : now.image();
		if (now != shown || looks != image || !Objects.equals(text, many)) {
			shown = now;
			image = looks;
			many = text;
			sprite.visible(now != null);
			if (now != null) sprite.view(now);
			none.visible = now == null;
			count.text(text);
			layout();
		}
		paint(h, back);
	}

	final Item shown() { return shown; }

	/**
	 * One right of the portrait's bars and one left of the quickslots, as their buttons are on a controller. Both are over
	 * the end of the bars when there is no room for that, and by the portrait on the smaller screens.
	 */
	private void place() {
		float left, top, step = WIDTH + GAP;
		boolean up = false;
		if (SPDSettings.interfaceSize() == 0) {
			left = status.left() + StatusPane.heroPaneExtraWidth + 33 + place * step;
			top = status.top() + 24;
		} else {
			left = status.left() + 162 + place * step;
			top = status.top() + 39 - HEIGHT;
			QuickSlotButton first = firstSlot();
			if (status.left() + 162 + BOXES * step - GAP > freeUntil()) { // both go up there, to stay next to each other
				left -= BOXES * step;
				top = status.top() - HEIGHT - 1;
				up = true;
				// A second row of quickslots can reach over the bars on a narrow screen.
				if (first != null && first.top() < top + HEIGHT) left = Math.min(left, first.left() - (BOXES - place) * step);
			} else if (place == 1) {
				if (first != null) { // it goes up with them when the inventory opens
					left = first.left() - GAP - WIDTH;
					top = first.bottom() - HEIGHT;
				}
			}
		}
		if (place == 0) beside = up ? left : Float.MAX_VALUE;
		if (left != x || top != y || width != WIDTH) setRect(left, top, WIDTH, HEIGHT);
	}

	private float freeUntil() {
		float until = camera().width;
		if (pane != null && pane.visible) until = Math.min(until, pane.left());
		QuickSlotButton first = firstSlot();
		return (first == null ? until : Math.min(until, first.left())) - 1;
	}

	/** The quickslot furthest to the left, or null. Those the player has not chosen to have lie below the screen. */
	private QuickSlotButton firstSlot() {
		QuickSlotButton first = null;
		for (QuickSlotButton b : QuickSlotButtonAccess.spdcoop$quickslots())
			if (b != null && b.isVisible() && b.width() > 0 && b.top() < camera().height && (first == null || b.left() < first.left())) first = b;
		return first;
	}

	/** Opens the button's wheel. */
	abstract void wheel();

	@Override protected void onRightClick() { wheel(); }

	@Override
	protected boolean onLongClick() {
		wheel();
		return true;
	}
}
