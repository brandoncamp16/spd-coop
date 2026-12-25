package spdcoop.server.headless.mixin;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import spdcoop.server.headless.Stage;

/** The Tengu's cell door slams shut the moment the first hero steps inside, sealing the floor
 *  while a friend is still walking up the hallway behind them. The fight waits until every
 *  living hero of the floor is past the door's row; then it starts exactly as it always did. */
@Mixin(PrisonBossLevel.class)
abstract class TenguDoorMixin {

	/** The row the door to the Tengu's cell sits on: tenguCell.top in the level's own geometry.
	 *  A hero is only "inside" once they are on a row below this one. */
	private static final int DOOR_ROW = 23;

	/** Holds the fight open while a friend is still outside the door. The trigger is the hero
	 *  stepping past the door's row, so this runs mid-step; cancelling leaves them standing
	 *  inside and the next step re-evaluates it, so nobody is ever stuck waiting on a move. */
	@Inject(method = "progress", at = @At("HEAD"), cancellable = true)
	private void spdcoop$waitForTheLastHero(CallbackInfo ci) {
		PrisonBossLevel level = (PrisonBossLevel) (Object) this;
		if (level.state() != PrisonBossLevel.State.START) return;
		if (Stage.allInside == null || Stage.allInside.test(Dungeon.hero, cell -> cell / level.width() > DOOR_ROW)) return;
		ci.cancel();
	}
}