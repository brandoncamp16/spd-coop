package spdcoop.realtime.mixin;

import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Toast;
import com.shatteredpixel.shatteredpixeldungeon.ui.Toolbar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameScene.class)
public interface SelectorAccess {
	@Accessor("cellSelector") static CellSelector spdcoop$selector() { throw new AssertionError(); }
	@Accessor("prompt") Toast spdcoop$prompt();
	@Accessor("toolbar") Toolbar spdcoop$bar();
}
