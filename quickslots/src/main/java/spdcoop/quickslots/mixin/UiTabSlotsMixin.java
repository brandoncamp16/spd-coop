package spdcoop.quickslots.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.shatteredpixel.shatteredpixeldungeon.ui.Toolbar;
import com.watabou.noosa.ui.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.Choice;
import spdcoop.base.ui.Rows;
import spdcoop.base.ui.SlotBar;
import spdcoop.quickslots.SlotRoom;

/** How many extra quickslots there are, and whether they are stacked: after the rows the base mod has put in order. */
@Mixin(targets = "com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings$UITab")
abstract class UiTabSlotsMixin extends Component {
	@Unique private OptionSlider spdcoop$extra;
	@Unique private Choice spdcoop$rows;

	@Inject(method = "createChildren", at = @At("TAIL"))
	private void spdcoop$slots(CallbackInfo ci) {
		SlotRoom.begin();
		add(spdcoop$rows = new Choice("Quick Slots", () -> SlotBar.inOneRow() ? 1 : 0, i -> {
			SlotBar.inOneRow(i == 1);
			spdcoop$show();
		}, "Stacked", "Long"));
		spdcoop$rows.enable(SlotBar.extra() > 0);
		add(spdcoop$extra = new OptionSlider("Extra Quick Slots", "0", "" + SlotBar.USUAL, 0, SlotBar.USUAL) {
			@Override
			protected void onChange() {
				SlotBar.extra(getSelectedValue());
				spdcoop$rows.enable(getSelectedValue() > 0);
				spdcoop$show();
			}
		});
		spdcoop$extra.setSelectedValue(SlotBar.extra());
		Rows.small(spdcoop$extra);
	}

	@Unique
	private static void spdcoop$show() {
		Toolbar.updateLayout();
		GameScene.layoutTags(); // the toolbar's height may have changed
	}

	@Inject(method = "layout", at = @At("TAIL"))
	private void spdcoop$place(CallbackInfo ci) {
		height = new Rows(width).space(height).row(spdcoop$extra).row(spdcoop$rows).bottom();
	}
}
