package spdcoop.base.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.ModMetadata;

/**
 * Which mods to list, what to call them and where to get them. The pieces of the co-op mod are one line
 * between them; every other mod has a line of its own. The game itself, api and base are not listed.
 */
public final class Mods {

	/** One line on the Mods window and the title screen. */
	public static final class Entry {
		/** What the line says. */
		public final String name;
		/** The version that is installed. */
		public final String version;
		/** The page to download from, or null if the mod does not name one. */
		public final String page;
		/** "owner/name" on GitHub to look for releases at, or null if there is nothing to check. */
		public final String repo;
		/** What has to be installed for it to work, or empty if it does. */
		public final List<String> needs;

		Entry(String name, String version, String page, String repo) { this(name, version, page, repo, List.of()); }

		Entry(String name, String version, String page, String repo, List<String> needs) {
			this.name = name;
			this.version = version;
			this.page = page;
			this.repo = repo;
			this.needs = needs;
		}

		/** "Real Time Combat and Controller Support". */
		public String needed() {
			int last = needs.size() - 1;
			return last < 1 ? String.join("", needs) : String.join(", ", needs.subList(0, last)) + " and " + needs.get(last);
		}
	}

	private static final String REPO = "brandoncamp16/spd-coop";
	private static final String PAGE = "https://github.com/" + REPO;
	/** The key a mod names its download page with in its fabric.mod.json. */
	private static final String UPDATE_PAGE = "update_page";
	private static final String COOP = "spdcoop-client";
	/** Ours that are mods to a player, in this order. */
	private static final List<String> OURS = List.of(COOP, "spdcoop-splitscreen", "spdcoop-realtime", "spdcoop-controller", "spdcoop-quickslots", "spdcoop-soundtrack", "spdcoop-shopkeeper", "spdcoop-dropamount");
	/** What the loader left out because of what it needs: a line for each, with its id, name, version and what is missing. */
	private static final String OFF = "spdcoop.off";
	/** What mods run on, and not mods to anyone who plays. */
	private static final Set<String> HIDDEN = Set.of("shatteredpd", "fabric", "java", "fabricloader", "mixinextras");

	private Mods() {}

	/** Those that are installed and do nothing, because they need others. */
	public static List<Entry> off() { return installed().stream().filter(e -> !e.needs.isEmpty()).toList(); }

	/** By id, what the loader says it left out. */
	static Map<String, Entry> off(String lines) {
		Map<String, Entry> out = new LinkedHashMap<>();
		for (String line : lines.split("\n")) {
			String[] s = line.split("\t");
			if (s.length < 4) continue;
			boolean ours = s[0].startsWith("spdcoop-");
			out.put(s[0], new Entry(s[1], s[2], ours ? PAGE : null, ours ? REPO : null, List.of(s).subList(3, s.length)));
		}
		return out;
	}

	/** Everything worth listing, in the order the pictures show, ours first. */
	public static List<Entry> installed() {
		List<Entry> out = new ArrayList<>();
		try {
			Collection<ModContainer> all = FabricLoader.getInstance().getAllMods();
			Map<String, Entry> off = off(System.getProperty(OFF, ""));
			for (String id : OURS) {
				ModMetadata m = of(all, id);
				if (m != null) out.add(new Entry(m.getName(), m.getVersion().toString(), PAGE, REPO));
				else if (off.containsKey(id)) out.add(off.remove(id));
			}
			for (ModContainer mod : all) {
				ModMetadata m = mod.getMetadata();
				String id = m.getId();
				if (id == null || id.startsWith("spdcoop-") || HIDDEN.contains(id)) continue;
				String page = null;
				if (m.containsCustomValue(UPDATE_PAGE) && m.getCustomValue(UPDATE_PAGE).getType() == CustomValue.CvType.STRING) {
					page = m.getCustomValue(UPDATE_PAGE).getAsString().strip();
					if (page.isEmpty()) page = null;
				}
				out.add(new Entry(m.getName(), m.getVersion().toString(), page, repoOf(page)));
			}
			out.addAll(off.values());
		} catch (Throwable t) {
			// not under Fabric, or the metadata could not be read: there is nothing to list
		}
		return out;
	}

	/** The version of the co-op mod itself, for the title screen. */
	public static String coopVersion() {
		try {
			ModMetadata m = of(FabricLoader.getInstance().getAllMods(), COOP);
			return m != null ? m.getVersion().toString() : "0.0.0";
		} catch (Throwable t) {
			return "0.0.0";
		}
	}

	private static ModMetadata of(Collection<ModContainer> all, String id) {
		for (ModContainer mod : all) if (id.equals(mod.getMetadata().getId())) return mod.getMetadata();
		return null;
	}

	/** The owner and name of a GitHub page, or null if the page is somewhere else. */
	static String repoOf(String page) {
		if (page == null) return null;
		String prefix = "https://github.com/";
		if (!page.startsWith(prefix)) return null;
		String rest = page.substring(prefix.length());
		int slash = rest.indexOf('/');
		if (slash <= 0) return null;
		String owner = rest.substring(0, slash);
		int end = rest.indexOf('/', slash + 1);
		String repo = end < 0 ? rest.substring(slash + 1) : rest.substring(slash + 1, end);
		return repo.isEmpty() ? null : owner + "/" + repo;
	}
}