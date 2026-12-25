package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.BitmapText;
import com.watabou.utils.GameMath;
import com.watabou.utils.GameSettings;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.ui.Mods;
import spdcoop.base.ui.ModsButton;
import spdcoop.base.ui.UpdateCheck;

/** Under the game's version on the title screen: ours, any mod with an update out, and how many mods there are. */
@Mixin(TitleScene.class)
abstract class ModsLineMixin extends PixelScene {
	private static final int GREY = 0x9A9A9A, YELLOW = 0xFFFF44;
	/** From one line to the next. */
	private static final float LINE = 7;

	@Shadow private BitmapText version;
	@Shadow private float uiAlpha;

	@Unique private final List<RenderedTextBlock> spdcoop$rows = new ArrayList<>();
	@Unique private ModsButton spdcoop$installed;
	@Unique private float spdcoop$versionX, spdcoop$versionY;

	@Inject(method = "create", at = @At("TAIL"))
	private void spdcoop$mods(CallbackInfo ci) {
		spdcoop$versionX = version.x;
		spdcoop$versionY = version.y;
		if (GameSettings.getBoolean("spdcoop_check_mod_updates", true)) UpdateCheck.daily();
		spdcoop$stack();
	}

	@Unique private void spdcoop$stack() {
		if (spdcoop$installed != null) spdcoop$installed.killAndErase();
		spdcoop$installed = null;
		for (RenderedTextBlock t : spdcoop$rows) t.killAndErase();
		spdcoop$rows.clear();
		version.visible = false; // it is written again in the size of the lines below it

		List<Mods.Entry> mods = Mods.installed();
		List<RenderedTextBlock> lines = new ArrayList<>();
		lines.add(spdcoop$line(version.text(), GREY));
		String coop = Mods.coopVersion();
		if (coop != null) lines.add(spdcoop$line("Co-op v" + coop, GREY));
		for (Mods.Entry e : mods)
			if (UpdateCheck.out(e)) lines.add(spdcoop$line(e.name + " v" + UpdateCheck.latest(e) + " Is Out", YELLOW));

		float right = spdcoop$versionX + version.width();
		float top = spdcoop$versionY + version.height() - LINE;
		long off = mods.stream().filter(e -> !e.runs()).count();
		ModsButton count = new ModsButton((mods.size() == 1 ? "1 Mod Installed" : mods.size() + " Mods Installed") + (off > 0 ? ", " + off + " Off" : ""));
		count.setRect(right - count.textWidth() - ModsButton.AROUND, top - 1, count.textWidth() + 2 * ModsButton.AROUND, count.textHeight() + 1 + ModsButton.AROUND);
		add(count);
		spdcoop$installed = count;
		count.onChanged = this::spdcoop$stack;
		for (int i = lines.size() - 1; i >= 0; i--) {
			RenderedTextBlock t = lines.get(i);
			top -= LINE;
			t.setPos(right - t.width(), top);
			align(t);
			add(t);
			spdcoop$rows.add(t);
		}
	}

	@Unique private RenderedTextBlock spdcoop$line(String words, int color) {
		RenderedTextBlock t = renderTextBlock(words, 6);
		t.hardlight(color);
		return t;
	}

	/** The arrow at the bottom hides every button; these go with them. */
	@Inject(method = "updateFade", at = @At("TAIL"))
	private void spdcoop$fadeMods(CallbackInfo ci) {
		float alpha = GameMath.gate(0f, uiAlpha, 1f);
		for (RenderedTextBlock t : spdcoop$rows) t.alpha(alpha);
		if (spdcoop$installed != null) {
			spdcoop$installed.enable(alpha != 0);
			spdcoop$installed.alpha(alpha);
		}
	}
}
