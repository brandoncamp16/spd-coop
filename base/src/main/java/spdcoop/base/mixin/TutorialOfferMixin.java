package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.tutorial.Practice;
import spdcoop.base.tutorial.Tutorials;
import spdcoop.base.ui.WndNeeds;

/** The title screen ends the practice, and offers it to whoever has not seen it. Before that it tells what is missing for a mod. */
@Mixin(TitleScene.class)
abstract class TutorialOfferMixin extends PixelScene {
	@Inject(method = "create", at = @At("HEAD"))
	private void spdcoop$over(CallbackInfo ci) { Practice.stop(); }

	@Inject(method = "create", at = @At("TAIL"))
	private void spdcoop$offer(CallbackInfo ci) {
		var members = this.members;
		add(new Gizmo() {
			/** A little later: other mods add their buttons first, and a controller takes a moment to be found. */
			private float wait = 0.6f;
			private boolean offered;

			@Override
			public void update() {
				if (wait <= 0 && !offered && members.stream().noneMatch(g -> g instanceof Window)) {
					if (WndNeeds.tell()) return;
					offered = true;
					Tutorials.offer();
				}
				wait -= Game.elapsed;
			}
		});
	}
}
