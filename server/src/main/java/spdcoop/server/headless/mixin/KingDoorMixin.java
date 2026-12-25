package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.levels.CityBossLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.headless.Stage;

/** The Dwarf King's door locks behind the first hero inside. Like the Tengu's, it waits for the others. */
@Mixin(CityBossLevel.class)
abstract class KingDoorMixin {
	@Shadow @Final private static int bottomDoor;

	@Redirect(method = "occupyCell", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/levels/CityBossLevel;seal()V"))
	private void spdcoop$waitForTheLastHero(CityBossLevel level) {
		if (Stage.allInside == null || Stage.allInside.test(Dungeon.hero, cell -> cell < bottomDoor)) level.seal();
	}
}
