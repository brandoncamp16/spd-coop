package spdcoop.loader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.impl.metadata.DependencyOverrides;
import net.fabricmc.loader.impl.metadata.LoaderModMetadata;
import net.fabricmc.loader.impl.metadata.ModMetadataParser;
import net.fabricmc.loader.impl.metadata.ParseMetadataException;
import net.fabricmc.loader.impl.metadata.VersionOverrides;
import net.fabricmc.loader.impl.util.SystemProperties;

/**
 * Leaves out the mods that need another one which is not installed. Fabric Loader would not start the game at all then.
 * The game says what they need, on its title screen and in its list of mods. Wrong versions are still up to Fabric.
 */
final class Requirements {
	/** For the game: a line for each mod that is left out, with its id, name, version and what it needs, see {@link #lines}. */
	static final String PROPERTY = "spdcoop.off";
	/** What is always there. */
	private static final Set<String> THERE = Set.of("shatteredpd", "java", "fabricloader", "mixinextras");
	/** Pieces of our mods, which a player does not know as mods. */
	private static final Set<String> PIECES = Set.of("spdcoop-api", "spdcoop-base", "spdcoop-net", "spdcoop-server", "spdcoop-testkit");
	/** What a mod that is not here cannot tell us itself. The same as in its fabric.mod.json. */
	static final Map<String, String> NAMES = Map.ofEntries(
			Map.entry("spdcoop-api", "Mod API"),
			Map.entry("spdcoop-base", "Mod Base"),
			Map.entry("spdcoop-net", "Co-op Network"),
			Map.entry("spdcoop-server", "Co-op Server"),
			Map.entry("spdcoop-client", "Co-op Multiplayer"),
			Map.entry("spdcoop-realtime", "Real Time Combat"),
			Map.entry("spdcoop-controller", "Controller Support"),
			Map.entry("spdcoop-splitscreen", "Splitscreen"),
			Map.entry("spdcoop-quickslots", "Expanded Quick Slots"),
			Map.entry("spdcoop-soundtrack", "Enhanced Audio"),
			Map.entry("spdcoop-shopkeeper", "Killable Shopkeeper"),
			Map.entry("spdcoop-dropamount", "Drop Amount"));

	/** {@code brings} is every id it stands for, its own too. */
	record Mod(String id, String name, String version, String about, Set<String> brings, Set<String> needs) {}

	/** A mod that is left out, and the ids that have to be installed for it. */
	record Off(Mod mod, Set<String> missing) {}

	private Requirements() {}

	/** Tells Fabric which mods to leave out, and the game why. Returns those that lack something; {@code unwanted} ones the player has switched off. */
	static List<Off> apply(List<Mod> all, Set<String> unwanted) {
		List<Off> off = check(all.stream().filter(m -> !unwanted.contains(m.id)).toList());
		Set<String> out = new TreeSet<>(unwanted);
		for (Off o : off) out.add(o.mod.id);
		if (out.isEmpty()) return off;
		String others = System.getProperty(SystemProperties.DISABLE_MOD_IDS, "");
		String ours = String.join(",", out);
		System.setProperty(SystemProperties.DISABLE_MOD_IDS, others.isEmpty() ? ours : others + "," + ours);
		if (!unwanted.isEmpty()) System.out.println("Switched off: " + String.join(", ", unwanted));
		System.setProperty(PROPERTY, lines(off));
		for (Off o : off) System.out.println(o.mod.name + " is off. It needs: " + String.join(", ", names(o.missing)));
		return off;
	}

	/** Whether what all our mods stand on is missing. Then none of them could say so in the game. */
	static boolean baseless(List<Off> off) { return off.stream().anyMatch(o -> o.missing.contains("spdcoop-api") || o.missing.contains("spdcoop-base")); }

	static String explain(List<Off> off) {
		Set<String> missing = new TreeSet<>();
		for (Off o : off) missing.addAll(o.missing);
		return "Some files are missing from the mods folder:\n" + String.join("\n", names(missing)) + "\n\nPut them back, or install the mods again.";
	}

	static List<Off> check(List<Mod> all) {
		Map<String, Mod> by = new HashMap<>();
		for (Mod m : all) for (String id : m.brings) by.put(id, m);
		List<Off> out = new ArrayList<>();
		for (Mod m : all) {
			Set<String> missing = new TreeSet<>();
			follow(m, by, new HashSet<>(), missing);
			if (!missing.isEmpty()) out.add(new Off(m, missing));
		}
		return out;
	}

	/** What is needed by what it needs counts too: with that installed, all of them work. */
	private static void follow(Mod m, Map<String, Mod> by, Set<Mod> seen, Set<String> missing) {
		if (!seen.add(m)) return;
		for (String id : m.needs) {
			if (THERE.contains(id)) continue;
			Mod next = by.get(id);
			if (next == null) missing.add(id);
			else follow(next, by, seen, missing);
		}
	}

	private static List<String> names(Set<String> ids) { return ids.stream().map(id -> NAMES.getOrDefault(id, id)).sorted().toList(); }

	/** Tabs between the parts. What it needs comes last, as many parts as there are. */
	static String lines(List<Off> off) {
		return off.stream().filter(o -> !PIECES.contains(o.mod.id))
				.map(o -> String.join("\t", o.mod.id, plain(o.mod.name), plain(o.mod.version), String.join("\t", names(o.missing)))).collect(Collectors.joining("\n"));
	}

	private static String plain(String s) { return s.replaceAll("\\s+", " "); }

	/** Everything in the folder that says what it is. Fabric complains about the rest. */
	static List<Mod> read(Path folder) {
		List<Mod> out = new ArrayList<>();
		if (!Files.isDirectory(folder)) return out;
		try (DirectoryStream<Path> jars = Files.newDirectoryStream(folder, "*.jar")) {
			for (Path jar : jars) {
				Mod m;
				try (InputStream in = Files.newInputStream(jar)) {
					m = read(in, jar.toString());
				} catch (IOException | ParseMetadataException | RuntimeException e) {
					System.err.println("Could not read " + jar + ": " + e);
					continue;
				}
				if (m != null) out.add(m);
			}
		} catch (IOException e) {
			System.err.println("Could not read " + folder + ": " + e);
		}
		return out;
	}

	/** Null if there is no mod in it. A mod may have others inside, and brings them along. */
	private static Mod read(InputStream jar, String path) throws IOException, ParseMetadataException {
		LoaderModMetadata is = null;
		Set<String> brings = new HashSet<>();
		ZipInputStream zip = new ZipInputStream(jar);
		for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
			if (e.getName().equals("fabric.mod.json")) {
				is = ModMetadataParser.parseMetadata(new ByteArrayInputStream(zip.readAllBytes()), path, List.of(), new VersionOverrides(), new DependencyOverrides(Path.of("config")), false);
			} else if (e.getName().startsWith("META-INF/jars/") && e.getName().endsWith(".jar")) {
				Mod inner = read(new ByteArrayInputStream(zip.readAllBytes()), path + "!" + e.getName());
				if (inner != null) brings.addAll(inner.brings);
			}
		}
		if (is == null) return null;
		brings.add(is.getId());
		brings.addAll(is.getProvides());
		Set<String> needs = is.getDependencies().stream().filter(d -> d.getKind() == ModDependency.Kind.DEPENDS).map(ModDependency::getModId).collect(Collectors.toSet());
		return new Mod(is.getId(), is.getName(), is.getVersion().getFriendlyString(), is.getDescription(), brings, needs);
	}
}
