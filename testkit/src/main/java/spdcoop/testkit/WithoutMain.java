package spdcoop.testkit;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** Loads every class the mods patch, with only some of them there. It uses nothing but the base mod, which is always there. */
public final class WithoutMain {
	private WithoutMain() {}

	public static void main(String[] args) {
		List<String> ids = FabricLoader.getInstance().getAllMods().stream().map(m -> m.getMetadata().getId()).filter(id -> id.startsWith("spdcoop-")).sorted().toList();
		MixinEnvironment.getCurrentEnvironment().audit();
		System.out.println("WITH " + String.join(",", ids));
		System.exit(0);
	}
}
