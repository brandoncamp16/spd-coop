package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import java.util.HashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Opens the original's turn queue to the real-time clock. */
@Mixin(Actor.class)
public interface ActorStatics {
	@Accessor("all") static HashSet<Actor> spdcoop$rtAll() { throw new AssertionError(); }
	/** Everyone on the floor, also who is away. The game itself only hands out copies. */
	@Accessor("chars") static HashSet<Char> spdcoop$rtChars() { throw new AssertionError(); }
	@Accessor("now") static void spdcoop$rtNow(float now) { throw new AssertionError(); }
	@Accessor("current") static void spdcoop$rtCurrent(Actor actor) { throw new AssertionError(); }
}
