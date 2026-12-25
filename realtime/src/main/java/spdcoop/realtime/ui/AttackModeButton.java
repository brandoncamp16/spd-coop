package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.watabou.noosa.ColorBlock;
import spdcoop.api.AttackMode;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.Settings;

/** Shows the attack mode, switches it on click, and has the weapon's cooldown as a bar under the word. */
public final class AttackModeButton extends StyledButton {
	public static final float WIDTH = 31, HEIGHT = 14;
	/** The part the word is in the middle of, and where the bar is, all inside the frame. */
	private static final float WORD = 11, SIDE = 3, BAR_TOP = 9, BAR = 2;
	private ColorBlock hollow, bar, shine;
	private String shown;

	public AttackModeButton() {
		super(Chrome.Type.GREY_BUTTON_TR, label(Settings.attackMode()), 6);
		shown = label(Settings.attackMode());
	}

	@Override
	protected void createChildren() {
		super.createChildren();
		add(hollow = new ColorBlock(1, 1, 0xFF11120F));
		add(bar = new ColorBlock(1, 1, 0xFFF2C05C));
		add(shine = new ColorBlock(1, 1, 0xFFF5DC95));
	}

	@Override
	protected void layout() {
		float all = height;
		height = WORD;
		super.layout();
		height = all;
		super.hotArea.height = all;
		bg.size(width, all);
		hollow.x = bar.x = shine.x = x + SIDE;
		hollow.y = bar.y = shine.y = y + BAR_TOP;
		hollow.size(width - 2 * SIDE, BAR);
	}

	@Override
	protected void onClick() {
		shown = label(Settings.nextAttackMode());
		text(shown);
	}

	/** The F6 key changed the mode. */
	public void refresh() { shown = label(Settings.attackMode()); text(shown); }

	@Override
	public void update() {
		super.update();
		// the mode can also change from the controller pad, which knows nothing about this widget
		String want = label(Settings.attackMode());
		if (!want.equals(shown)) {
			shown = want;
			text(want);
		}
		float fill = 1f;
		if (Dungeon.hero instanceof RtHero h && RealTime.active()) {
			float left = h.spdcoop$weapon().readyAt() - RealTime.world();
			fill = left <= 0 ? 1f : Math.max(0f, 1f - left / 1.5f);
		}
		bar.size((width - 2 * SIDE) * fill, BAR);
		shine.size((width - 2 * SIDE) * fill, BAR / 2);
		hollow.visible = bar.visible = shine.visible = RealTime.active();
	}

	static String label(AttackMode mode) {
		return switch (mode) {
			case AUTO -> "AUTO";
			case MANUAL -> "MANUAL";
		};
	}
}
