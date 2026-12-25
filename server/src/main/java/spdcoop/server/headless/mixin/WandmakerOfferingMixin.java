package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.headless.Stage;

/** There is only one cloud of dust and one berry. Where every hero gets a wand, one offering is enough for all. */
@Mixin(Wandmaker.class)
abstract class WandmakerOfferingMixin {
	@Redirect(method = "interact", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Belongings;getItem(Ljava/lang/Class;)Lcom/shatteredpixel/shatteredpixeldungeon/items/Item;"))
	private Item spdcoop$brought(Belongings own, Class<? extends Item> kind) {
		Item item = own.getItem(kind);
		return item != null || Stage.rewards == null ? item : Stage.rewards.offering(kind);
	}
}
