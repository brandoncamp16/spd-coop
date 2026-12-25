package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.MobSpawner;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.Respawns;

/** What makes enemies come back leaves it to {@link Respawns} how many and in what state. */
@Mixin(MobSpawner.class)
abstract class SpawnerMixin {
	@Redirect(method = "act", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/levels/Level;mobLimit()I"))
	private int spdcoop$room(Level level) { return Respawns.limit(level.mobLimit()); }

	@Redirect(method = "act", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/levels/Level;spawnMob(I)Z"))
	private boolean spdcoop$spawn(Level level, int far) { return Respawns.spawn(level, far); }
}
