package spdcoop.client.mixin;

import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Group.class)
public interface MembersAccess {
	@Accessor("members") ArrayList<Gizmo> spdcoop$all();
}
