package spdcoop.realtime.mixin;

import com.watabou.input.GameAction;
import com.watabou.input.KeyBindings;
import java.util.LinkedHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The keys as they are now. The game makes a new map whenever the player changes one. */
@Mixin(KeyBindings.class)
public interface KeyBindingsAccess {
	@Accessor("bindings") static LinkedHashMap<Integer, GameAction> spdcoop$keys() { throw new AssertionError(); }
}
