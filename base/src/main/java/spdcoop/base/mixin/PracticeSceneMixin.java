package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.GameLog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.base.tutorial.LessonBox;
import spdcoop.base.tutorial.Practice;
import spdcoop.base.tutorial.Tips;

/** Runs the lessons and the tips along with the dungeon. */
@Mixin(GameScene.class)
abstract class PracticeSceneMixin extends PixelScene {
	@Inject(method = "create", at = @At("TAIL"))
	private void spdcoop$box(CallbackInfo ci) {
		if (!Practice.on()) return;
		LessonBox box = new LessonBox();
		box.camera = uiCamera;
		add(box);
		GameLog.wipe(); // "You return to floor 1"
	}

	@Inject(method = "update", at = @At("TAIL"))
	private void spdcoop$lessons(CallbackInfo ci) {
		Practice.frame();
		Tips.frame();
	}
}
