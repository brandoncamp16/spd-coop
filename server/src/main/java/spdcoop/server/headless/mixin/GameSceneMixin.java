package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.effects.CheckedCell;
import com.shatteredpixel.shatteredpixeldungeon.effects.TargetedCell;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.watabou.noosa.particles.Emitter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import spdcoop.server.headless.Stage;

/** Rule code adds creatures, items and gases through the scene, so these still have to work. */
@Mixin(GameScene.class)
abstract class GameSceneMixin {
	/** @author spd-coop @reason no window */
	@Overwrite public static void add(Heap heap) { Stage.add(heap); }
	/** @author spd-coop @reason no window; items falling into a chasm still need a sprite */
	@Overwrite public static void discard(Heap heap) { Stage.add(heap); }
	/** @author spd-coop @reason no window */
	@Overwrite public static void add(Blob gas) { Stage.add(gas); }
	/** @author spd-coop @reason no window */
	@Overwrite public static void add(Mob mob) { Stage.add(mob, 0f); }
	/** @author spd-coop @reason no window */
	@Overwrite public static void add(Mob mob, float delay) { Stage.add(mob, delay); }
	/** @author spd-coop @reason the choice is a remote player's */
	@Overwrite public static void selectCell(CellSelector.Listener listener) { if (Stage.asker != null) Stage.asker.cell(listener); }
	/** @author spd-coop @reason the window is for a remote player */
	@Overwrite public static void show(Window wnd) { if (Stage.asker != null) Stage.asker.window(wnd); }
	/** @author spd-coop @reason the choice is a remote player's */
	@Overwrite public static WndBag selectItem(WndBag.ItemSelector listener) {
		if (Stage.asker != null) Stage.asker.item(listener);
		return null;
	}
	/** @author spd-coop @reason the players' windows show it */
	@Overwrite public static TargetedCell targetedCell(int pos, float delay) {
		Stage.warning(pos, delay);
		return null;
	}
	/** @author spd-coop @reason the players' windows show it */
	@Overwrite public static CheckedCell checkedCell(int pos, int source) {
		Stage.checked(pos, source);
		return null;
	}
	/** @author spd-coop @reason the banner is for a window */
	@Overwrite public static void bossSlain() { if (Stage.slain != null) Stage.slain.run(); }
	/** @author spd-coop @reason no window */
	@Overwrite public static Emitter emitter() { return Stage.emitter(); }
	/** @author spd-coop @reason no window */
	@Overwrite public static Emitter floorEmitter() { return Stage.emitter(); }
}
