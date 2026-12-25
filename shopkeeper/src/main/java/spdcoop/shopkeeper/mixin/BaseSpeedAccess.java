package spdcoop.shopkeeper.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How fast a creature is by itself, whatever slows it down or speeds it up right now. */
@Mixin(Char.class)
public interface BaseSpeedAccess {
	@Accessor("baseSpeed")
	float spdcoop$baseSpeed();
}
