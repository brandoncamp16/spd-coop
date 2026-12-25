package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Toolbar;
import com.watabou.noosa.Game;
import com.watabou.noosa.ui.Component;
import java.util.function.Consumer;
import spdcoop.base.ui.Heading;
import spdcoop.base.ui.Rows;

/** The controller's part of Control Settings: one of these belongs to each such tab. */
public final class PadSettingsUi {
	private final RedButton buttons, preset, picture;
	private final Heading heading = new Heading("Controller");
	private final OptionSlider deadZone, steps;
	private final CheckBox vibration, glyphs, wheel, stay, dpad, next, sticky;

	public PadSettingsUi(Component tab) {
		tab.add(buttons = new RedButton("Controller Buttons") {
			@Override protected void onClick() { Game.scene().addToFront(new WndPadButtons()); }
		});
		tab.add(preset = new RedButton(PadSettings.modern() ? "Preset: Modern" : "Preset: Classic") {
			@Override protected void onClick() {
				PadSettings.modern(!PadSettings.modern());
				ShatteredPixelDungeon.seamlessResetScene(); // opens this window again: Modern has more to set
			}
		});
		tab.add(picture = new RedButton("Show Controller") {
			@Override protected void onClick() { Game.scene().addToFront(new WndPadLayout()); }
		});
		tab.add(heading);
		tab.add(deadZone = new OptionSlider("Stick Dead Zone", "0%", "90%", 0, 18) {
			@Override protected void onChange() { PadSettings.deadZone(getSelectedValue() * 5); }
		});
		deadZone.setSelectedValue(Math.round(PadSettings.deadZone() * 20));
		tab.add(steps = new OptionSlider("Step Speed", "Slow", "Fast", 1, 5) {
			@Override protected void onChange() { PadSettings.stepSpeed(getSelectedValue()); }
		});
		steps.setSelectedValue(PadSettings.stepSpeed());
		steps.visible = steps.active = PadSettings.modern();
		tab.add(sticky = box("Sticky Aiming Cursor", PadSettings.sticky(), PadSettings::sticky));
		sticky.visible = sticky.active = PadSettings.modern();
		tab.add(vibration = box("Vibration", PadSettings.vibration(), on -> {
			PadSettings.vibration(on);
			SPDSettings.vibration(on); // the game asks this one, and its own switch is not shown
		}));
		tab.add(glyphs = box("Button Hints", PadSettings.glyphs(), PadSettings::glyphs));
		tab.add(wheel = box("Item Wheel Only", PadSettings.wheel(), on -> {
			PadSettings.wheel(on);
			Toolbar.updateLayout();
			GameScene.layoutTags(); // the toolbar's height may have changed
		}));
		tab.add(stay = box("Stay In Section", PadSettings.stay(), PadSettings::stay));
		tab.add(dpad = box("D-Pad Only Inventory", PadSettings.dpadOnly(), PadSettings::dpadOnly));
		tab.add(next = box("Auto-Select Similar Item", PadSettings.nextAlike(), PadSettings::nextAlike));
		Rows.small(deadZone, steps);
	}

	private static CheckBox box(String name, boolean on, Consumer<Boolean> change) {
		CheckBox b = new CheckBox(name) {
			@Override
			protected void onClick() {
				super.onClick();
				change.accept(checked());
			}
		};
		b.checked(on);
		return b;
	}

	/** Everything on the tab from the top. Returns where it ends. */
	public float layout(Rows rows, RedButton keys, OptionSlider hold, OptionSlider pointer) {
		boolean modern = steps.visible;
		return rows.row(keys, buttons).row(hold).row(heading).row(preset, picture).row(pointer, deadZone, modern ? steps : null).row(vibration, glyphs).row(wheel, stay).row(dpad, next)
				.row(modern ? sticky : null).bottom();
	}
}
