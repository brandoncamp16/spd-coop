package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DwarfKing;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.headless.Stage;

/** The game leaves one crown. In a run there is one for every hero. */
@Mixin(DwarfKing.class)
abstract class MoreCrownsMixin {
	@Redirect(method = "die", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/levels/Level;drop(Lcom/shatteredpixel/shatteredpixeldungeon/items/Item;I)Lcom/shatteredpixel/shatteredpixeldungeon/items/Heap;"))
	private Heap spdcoop$crowns(Level level, Item what, int cell) {
		if (what instanceof KingsCrown && Stage.rewards != null) for (int i = Stage.rewards.party() - 1; i > 0; i--) level.drop(new KingsCrown(), cell).sprite.drop();
		return level.drop(what, cell);
	}
}
