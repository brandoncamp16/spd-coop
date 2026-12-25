package spdcoop.splitscreen.mixin;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.shatteredpixel.shatteredpixeldungeon.desktop.DesktopLauncher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.splitscreen.Guest;
import spdcoop.splitscreen.Splitscreen;

/** The window of a further player on this computer only shows once it is in its place, so that it never takes the keyboard away from the first. */
@Mixin(DesktopLauncher.class)
abstract class SplitLauncherMixin {
	@Redirect(method = "main", at = @At(value = "INVOKE", target = "Lcom/badlogic/gdx/backends/lwjgl3/Lwjgl3ApplicationConfiguration;setMaximized(Z)V"))
	private static void spdcoop$hidden(Lwjgl3ApplicationConfiguration config, boolean maximized) {
		config.setMaximized(maximized);
		if (!Splitscreen.guest()) return;
		config.setInitialVisible(false);
		Guest.prepare();
	}
}
