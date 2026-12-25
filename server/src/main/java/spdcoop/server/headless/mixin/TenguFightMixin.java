package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel;
import com.watabou.utils.Bundle;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.server.headless.Stage;
import spdcoop.server.headless.StoredItems;

/** The Tengu's fight rebuilds the whole floor twice, with only one hero in mind. */
@Mixin(PrisonBossLevel.class)
abstract class TenguFightMixin implements StoredItems {
	@Shadow private PrisonBossLevel.State state;
	@Shadow private Tengu tengu;
	@Shadow private ArrayList<Item> storedItems;

	@Override public List<Item> spdcoop$stored() { return storedItems; }

	/** Whoever is inside the new rock, or cut off by it, joins the hero the change was about. */
	@Inject(method = "progress", at = @At("RETURN"))
	private void spdcoop$together(CallbackInfo ci) {
		if (Stage.gather == null || state == PrisonBossLevel.State.START || state == PrisonBossLevel.State.FIGHT_START) return;
		// He leaves his cell from where he stood in it, and whoever hit him last may lie anywhere.
		Stage.gather.accept(state == PrisonBossLevel.State.FIGHT_PAUSE ? tengu.pos : Dungeon.hero.pos);
	}

	/** Earlier versions broke off when he was half beaten: he was gone, and the fight never went on. */
	@Inject(method = "restoreFromBundle", at = @At("RETURN"))
	private void spdcoop$goOn(Bundle bundle, CallbackInfo ci) {
		if (state != PrisonBossLevel.State.FIGHT_START || tengu != null) return;
		tengu = new Tengu();
		tengu.HP = tengu.HT / 2;
		state = PrisonBossLevel.State.FIGHT_PAUSE;
	}
}
