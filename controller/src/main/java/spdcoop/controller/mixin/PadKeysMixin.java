package spdcoop.controller.mixin;

import com.badlogic.gdx.Input;
import com.watabou.input.InputHandler;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import spdcoop.controller.MousePointer;
import spdcoop.controller.Pads;

/**
 * Developer testing without a controller: with the environment variable SPDCOOP_KEYS_AS_PAD=1, some
 * keyboard keys are controller input. W/A/S/D are the left stick, the arrows the right one, I/J/K/L the
 * D-pad, U/O/7/8 the bottom, right, left and top button, 9/0 the bumpers, 5/6 the triggers, P Start,
 * [ Back, ] and C a click of the left and right stick, N, M and B
 * the upper left, lower left and upper right paddle. Off for players unless they set the variable.
 * F9 makes them the next of four controllers, for several players.
 * Any other key means that the player has gone back to the keyboard.
 */
@Mixin(InputHandler.class)
abstract class PadKeysMixin {
	@Unique private static final Map<Integer, String> KEYS = Map.ofEntries(
			Map.entry(Input.Keys.I, "b11"), Map.entry(Input.Keys.K, "b12"), Map.entry(Input.Keys.J, "b13"), Map.entry(Input.Keys.L, "b14"),
			Map.entry(Input.Keys.U, "b0"), Map.entry(Input.Keys.O, "b1"), Map.entry(Input.Keys.NUM_7, "b2"), Map.entry(Input.Keys.NUM_8, "b3"),
			Map.entry(Input.Keys.NUM_9, "b9"), Map.entry(Input.Keys.NUM_0, "b10"), Map.entry(Input.Keys.NUM_5, "a4+"), Map.entry(Input.Keys.NUM_6, "a5+"),
			Map.entry(Input.Keys.P, "b6"), Map.entry(Input.Keys.LEFT_BRACKET, "b4"), Map.entry(Input.Keys.RIGHT_BRACKET, "b7"), Map.entry(Input.Keys.C, "b8"),
			Map.entry(Input.Keys.N, "b17"), Map.entry(Input.Keys.M, "b19"), Map.entry(Input.Keys.B, "b16"),
			Map.entry(Input.Keys.W, "a1-"), Map.entry(Input.Keys.S, "a1+"), Map.entry(Input.Keys.A, "a0-"), Map.entry(Input.Keys.D, "a0+"),
			Map.entry(Input.Keys.UP, "a3-"), Map.entry(Input.Keys.DOWN, "a3+"), Map.entry(Input.Keys.LEFT, "a2-"), Map.entry(Input.Keys.RIGHT, "a2+"));

	@Inject(method = "keyDown", at = @At("HEAD"), cancellable = true)
	private void spdcoop$down(int keyCode, CallbackInfoReturnable<Boolean> cir) { spdcoop$send(keyCode, true, cir); }

	@Inject(method = "keyUp", at = @At("HEAD"), cancellable = true)
	private void spdcoop$up(int keyCode, CallbackInfoReturnable<Boolean> cir) { spdcoop$send(keyCode, false, cir); }

	@Unique
	private static void spdcoop$send(int keyCode, boolean pressed, CallbackInfoReturnable<Boolean> cir) {
		String input = Pads.DEVELOPER ? KEYS.get(keyCode) : null;
		if (Pads.DEVELOPER && keyCode == Input.Keys.F9) {
			if (pressed) Pads.pretendNext();
			cir.setReturnValue(true);
			return;
		}
		if (input == null) {
			if (pressed) MousePointer.typed();
			return;
		}
		Pads.give(input, pressed ? 1 : 0);
		cir.setReturnValue(true);
	}
}
