package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.levels.CityLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.headless.Stage;

/** The imp's vault closes when the first hero comes out. Where every hero gets a reward, it stays open for those who have not been. */
@Mixin(CityLevel.class)
abstract class VaultDoorMixin {
	@Redirect(method = "activateTransition", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/mobs/npcs/Imp$Quest;isCompleted()Z"))
	private boolean spdcoop$closed() {
		return com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp.Quest.isCompleted() && (Stage.rewards == null || Stage.rewards.vaultClosed(Dungeon.hero));
	}
}
