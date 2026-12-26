package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM300;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.watabou.utils.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.headless.Stage;

/** The blobs of the Goo and the shards of the DM-300: as many as the game would leave, for every hero of the run. */
@Mixin({Goo.class, DM300.class})
abstract class MoreBossLootMixin {
	@Redirect(method = "die", at = @At(value = "INVOKE", target = "Lcom/watabou/utils/Random;chances([F)I"))
	private int spdcoop$forEverybody(float[] chances) {
		int usual = Random.chances(chances);
		return Stage.rewards == null ? usual : usual * Stage.rewards.party();
	}
}
