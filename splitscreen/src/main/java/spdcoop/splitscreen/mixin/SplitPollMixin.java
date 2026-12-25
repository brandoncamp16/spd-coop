package spdcoop.splitscreen.mixin;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import spdcoop.splitscreen.Guest;
import spdcoop.splitscreen.Splitscreen;

/**
 * GLFW looks at the active window on every frame and takes any window of GLFW's for one of its own process. Inside the first
 * player's window that is wrong, and the game would crash. So the window of a further player reads its messages by itself.
 */
@Mixin(Lwjgl3Application.class)
abstract class SplitPollMixin {
	@WrapOperation(method = "loop", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwPollEvents()V"))
	private void spdcoop$poll(Operation<Void> poll) {
		if (!Splitscreen.guest() || !Guest.messages()) poll.call();
	}
}
