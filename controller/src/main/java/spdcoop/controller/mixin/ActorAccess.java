package spdcoop.controller.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import java.util.HashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Everyone on the floor. The game itself only hands out copies, too slow to make for each enemy in each frame. */
@Mixin(Actor.class)
public interface ActorAccess {
	@Accessor("chars") static HashSet<Char> spdcoop$chars() { throw new AssertionError(); }
}
