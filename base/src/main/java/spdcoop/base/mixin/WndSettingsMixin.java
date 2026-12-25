package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTabbed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.GameplayTab;
import spdcoop.base.ui.SettingsTabs;

/** Adds the Gameplay tab before all others, and shows a controller for the tab that is about more than the keyboard. */
@Mixin(WndSettings.class)
abstract class WndSettingsMixin extends WndTabbed {
	/** The title screen asks for this one when the translation is not finished. */
	@Unique private static final int LANGUAGE = 5;

	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/ui/Icons;get(Lcom/shatteredpixel/shatteredpixeldungeon/ui/Icons;)Lcom/watabou/noosa/Image;"))
	private Icons spdcoop$icon(Icons icon) { return icon == Icons.KEYBOARD ? Icons.CONTROLLER : icon; }

	@Inject(method = "<init>", at = @At("TAIL"))
	private void spdcoop$gameplay(CallbackInfo ci) {
		boolean open = GameplayTab.last && WndSettings.last_index != LANGUAGE; // adding it says that it is not
		GameplayTab page = new GameplayTab();
		page.setSize(width, 0);
		add(page);
		add(SettingsTabs.gameplay(this, page));
		tabs.add(0, tabs.remove(tabs.size() - 1));
		resize(width, (int) Math.ceil(Math.max(height, page.height())));
		layoutTabs();
		if (open) select(0);
	}
}
