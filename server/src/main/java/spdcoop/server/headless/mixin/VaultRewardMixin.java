package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.ImpStatue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.server.headless.Stage;

/** Leaving the imp's vault, which more than one hero can be in. */
@Mixin(EscapeCrystal.class)
abstract class VaultRewardMixin {
	/** One statue counts for everybody who gets a reward. */
	@Redirect(method = "execute", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/hero/Belongings;getItem(Ljava/lang/Class;)Lcom/shatteredpixel/shatteredpixeldungeon/items/Item;"))
	private Item spdcoop$statue(Belongings own, Class<? extends Item> kind) {
		Item item = own.getItem(kind);
		return item == null && kind == ImpStatue.class && Stage.rewards != null && Stage.rewards.statue() ? new ImpStatue() : item;
	}

	/** What the hero cannot take along is for those who come after. */
	@Inject(method = "leaveVault", at = @At("HEAD"))
	private void spdcoop$leave(Item keeps, int score, CallbackInfo ci) {
		if (Stage.rewards != null) Stage.rewards.leaveVault(Dungeon.hero, keeps);
	}

	/** Whoever leaves later with less does not spoil what was reached before. */
	@Redirect(method = "leaveVault", at = @At(value = "INVOKE", target = "Lcom/shatteredpixel/shatteredpixeldungeon/actors/mobs/npcs/Imp$Quest;complete(I)V"))
	private void spdcoop$score(int score) {
		if (Stage.rewards == null) Imp.Quest.complete(score);
		else Stage.rewards.vaultScore(score);
	}
}
