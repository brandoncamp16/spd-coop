package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndSadGhost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.server.headless.Stage;

/** The ghost rewards one hero or, if the rules say so, each. Two who have its window open cannot both take the one thing. */
@Mixin(WndSadGhost.class)
abstract class GhostRewardMixin {
	@Shadow Ghost ghost;

	@Inject(method = "selectReward", at = @At("HEAD"), cancellable = true)
	private void spdcoop$perHero(Item reward, CallbackInfo ci) {
		if (Stage.rewards == null || reward == null || !Stage.rewards.ghost(Dungeon.hero, ghost, reward)) return;
		ci.cancel();
		((Window) (Object) this).hide();
	}
}
