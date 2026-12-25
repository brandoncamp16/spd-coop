package spdcoop.loader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.game.GameProvider;
import net.fabricmc.loader.impl.game.patch.GameTransformer;
import net.fabricmc.loader.impl.launch.FabricLauncher;
import net.fabricmc.loader.impl.metadata.BuiltinModMetadata;
import net.fabricmc.loader.impl.util.Arguments;

/**
 * Teaches Fabric Loader how to start this game. The jar is only ever read: mods change
 * classes in memory through Mixin. The only patch here is {@link HeadlessSprites}, for test runs.
 */
public final class SpdGameProvider implements GameProvider {
	static final String DESKTOP_MAIN = "com.shatteredpixel.shatteredpixeldungeon.desktop.DesktopLauncher";

	static GameLocator.Game game;
	/** Class to start instead of the game's own launcher, or null. */
	static String entrypoint;

	private final GameTransformer transformer = new GameTransformer(new HeadlessSprites());
	private final Arguments arguments = new Arguments();

	@Override public String getGameId() { return "shatteredpd"; }
	@Override public String getGameName() { return "Shattered Pixel Dungeon"; }
	@Override public String getRawGameVersion() { return game.version(); }
	@Override public String getNormalizedGameVersion() { return game.version(); }
	@Override public String getEntrypoint() { return entrypoint != null ? entrypoint : DESKTOP_MAIN; }
	@Override public Path getLaunchDirectory() { return Path.of("").toAbsolutePath(); }
	@Override public boolean requiresUrlClassLoader() { return false; }
	@Override public boolean isEnabled() { return true; }
	@Override public GameTransformer getEntrypointTransformer() { return transformer; }
	@Override public Arguments getArguments() { return arguments; }
	@Override public String[] getLaunchArguments(boolean sanitize) { return arguments.toArray(); }
	@Override public boolean canOpenErrorGui() { return entrypoint == null; }

	@Override
	public Collection<BuiltinMod> getBuiltinMods() {
		return List.of(new BuiltinMod(List.of(game.jar()),
				new BuiltinModMetadata.Builder(getGameId(), getNormalizedGameVersion()).setName(getGameName()).build()));
	}

	@Override
	public Set<BuiltinTransform> getBuiltinTransforms(String className) {
		// Opens package-private members to mixins, and applies mods' access wideners.
		return className.startsWith("com.shatteredpixel.") || className.startsWith("com.watabou.")
				? EnumSet.of(BuiltinTransform.WIDEN_ALL_PACKAGE_ACCESS, BuiltinTransform.CLASS_TWEAKS)
				: EnumSet.noneOf(BuiltinTransform.class);
	}

	@Override
	public boolean locateGame(FabricLauncher launcher, String[] args) {
		arguments.parse(args);
		return game != null;
	}

	@Override
	public void initialize(FabricLauncher launcher) {
		// Our own libraries stay outside the game's class loader.
		launcher.setValidParentClassPath(new ArrayList<>(launcher.getClassPath()));
		transformer.locateEntrypoints(launcher, List.of(game.jar()));
	}

	@Override
	public void unlockClassPath(FabricLauncher launcher) {
		launcher.addToClassPath(game.jar());
		publishManifest();
	}

	/**
	 * The game reads its version from its jar's manifest, which Fabric's class loader does not
	 * expose. It falls back to system properties of the same names, so fill those in.
	 */
	private static void publishManifest() {
		try (JarFile jar = new JarFile(game.jar().toFile())) {
			Attributes manifest = jar.getManifest().getMainAttributes();
			for (String name : List.of("Specification-Title", "Specification-Version", "Implementation-Title", "Implementation-Version"))
				System.setProperty(name, manifest.getValue(name));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public void launch(ClassLoader loader) {
		try {
			FabricLoaderImpl.INSTANCE.invokeEntrypoints("main", ModInitializer.class, ModInitializer::onInitialize);
			MethodHandle main = MethodHandles.lookup().findStatic(loader.loadClass(getEntrypoint()), "main",
					MethodType.methodType(void.class, String[].class));
			main.invokeExact(arguments.toArray());
			// The player has changed the mods and wants to go on playing.
			if (ModChoice.wantsAgain()) System.exit(ModChoice.AGAIN);
		} catch (RuntimeException | Error e) {
			throw e;
		} catch (Throwable t) {
			throw new RuntimeException("The game failed to start", t);
		}
	}
}
