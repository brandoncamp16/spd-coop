package spdcoop.base.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether the full-size inventory is open when a dungeon comes up. */
@Mixin(GameScene.class)
public interface InventoryOpenAccess {
	@Accessor("invVisible")
	static void spdcoop$open(boolean open) { throw new AssertionError(); }
}
