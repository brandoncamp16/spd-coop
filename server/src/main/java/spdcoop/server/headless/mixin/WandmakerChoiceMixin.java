package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import spdcoop.server.headless.Stage;

/** The two wands in the wandmaker's window, which want the offering to be in the hero's bag. */
@Mixin(targets = {"com.shatteredpixel.shatteredpixeldungeon.windows.WndWandmaker$1", "com.shatteredpixel.shatteredpixeldungeon.windows.WndWandmaker$2"})
abstract class WandmakerChoiceMixin {
	@Redirect(method = "onClick", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Belongings;contains(Lcom/shatteredpixel/shatteredpixeldungeon/items/Item;)Z"))
	private boolean spdcoop$has(Belongings own, Item offering) {
		return own.contains(offering) || Stage.rewards != null && Stage.rewards.owed(Dungeon.hero);
	}
}
