package spdcoop.tools;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;

/** Fails if anything from the game is in the repo or our jars, or if shared code cannot run in a browser. */
public final class RepoRules {
	private static final Pattern GAME_PACKAGE = Pattern.compile("(?m)^\\s*package\\s+com\\.(shatteredpixel|watabou)\\b");
	private static final Pattern BANNED_FILE =
			Pattern.compile("(?i).*\\.(png|jpe?g|gif|ogg|mp3|wav|ttf|otf|fnt|class|jar|zip|dex|apk|wasm)");
	/** Recordings the players made themselves. They are still compared with the game's files. */
	private static final Pattern OWN_MUSIC = Pattern.compile("soundtrack/src/main/resources/spdcoop/soundtrack/[a-z_]+\\.(ogg|wav)");
	private static final String WRAPPER = "gradle/wrapper/gradle-wrapper.jar";
	/** Packages that must also compile for the web version. */
	private static final Set<String> BROWSER_SAFE = Set.of("spdcoop/api/", "spdcoop/net/");
	private static final Pattern NOT_IN_BROWSER = Pattern.compile("java/lang/(Thread|Process|ProcessBuilder|ClassLoader)"
			+ "|java/(net|nio/file|lang/reflect|util/concurrent)/.*|sun/.*");
	/** Smaller files can match by chance. */
	private static final int MIN_SIZE = 64;

	private RepoRules() {}

	public static void main(String[] args) throws Exception {
		Path gameJar = Path.of(args[0]), repo = Path.of(args[1]), staged = Path.of(args[2]), release = Path.of(args[3]);
		Map<String, String> game = new HashMap<>();
		try (ZipFile z = new ZipFile(gameJar.toFile())) {
			for (ZipEntry e : z.stream().toList()) {
				byte[] data = read(z, e);
				if (data.length > MIN_SIZE) game.put(hash(data), e.getName());
			}
		}
		List<String> problems = new ArrayList<>();
		int files = 0;
		for (String name : repoFiles(repo)) {
			Path p = repo.resolve(name);
			if (!Files.isRegularFile(p)) continue;
			files++;
			problems.addAll(checkFile(name, Files.readAllBytes(p), game));
		}
		int jars = 0;
		try (Stream<Path> s = Files.walk(staged)) {
			for (Path jar : s.filter(p -> p.toString().endsWith(".jar")).toList()) {
				jars++;
				try (ZipFile z = new ZipFile(jar.toFile())) {
					for (ZipEntry e : z.stream().toList())
						problems.addAll(checkEntry(jar.getFileName().toString(), e.getName(), read(z, e), game));
				}
			}
		}
		// What players download has jars in it.
		Set<String> had = new TreeSet<>();
		try (ZipFile z = new ZipFile(release.toFile())) {
			for (ZipEntry e : z.stream().toList()) {
				byte[] data = read(z, e);
				String in = release.getFileName().toString();
				problems.addAll(checkEntry(in, e.getName(), data, game));
				if (!e.getName().endsWith(".jar")) continue;
				had.add(e.getName());
				java.util.zip.ZipInputStream inner = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(data));
				for (ZipEntry i; (i = inner.getNextEntry()) != null; ) problems.addAll(checkEntry(in + "!" + e.getName(), i.getName(), inner.readAllBytes(), game));
			}
		}
		if (had.stream().noneMatch(n -> n.startsWith("bundle/mods/base-")) || had.stream().anyMatch(n -> n.contains("testkit"))) problems.add("the release has the wrong jars in it: " + had);
		if (files == 0 || jars == 0 || game.isEmpty()) problems.add("nothing was checked: files=" + files + " jars=" + jars);
		problems.forEach(p -> System.err.println("PROBLEM " + p));
		System.out.printf("REPO RULES %s: %d files, %d jars, compared with %d game files%n",
				problems.isEmpty() ? "PASSED" : "FAILED", files, jars, game.size());
		if (!problems.isEmpty()) System.exit(1);
	}

	static List<String> checkFile(String name, byte[] data, Map<String, String> game) {
		List<String> out = new ArrayList<>();
		if (!name.equals(WRAPPER) && !OWN_MUSIC.matcher(name).matches() && BANNED_FILE.matcher(name).matches()) out.add(name + " is a binary or asset file");
		String same = game.get(hash(data));
		if (same != null) out.add(name + " is the game's " + same);
		if (name.endsWith(".java") && GAME_PACKAGE.matcher(new String(data, StandardCharsets.UTF_8)).find())
			out.add(name + " is in one of the game's packages; use a mixin instead");
		return out;
	}

	static List<String> checkEntry(String jar, String name, byte[] data, Map<String, String> game) {
		List<String> out = new ArrayList<>();
		if (name.startsWith("com/shatteredpixel/") || name.startsWith("com/watabou/")) out.add(jar + " contains " + name);
		String same = game.get(hash(data));
		if (same != null) out.add(jar + " contains the game's " + same);
		if (name.endsWith(".class") && BROWSER_SAFE.stream().anyMatch(name::startsWith)) {
			for (String used : references(data))
				if (NOT_IN_BROWSER.matcher(used).matches()) out.add(name + " uses " + used + ", which browsers cannot run");
		}
		return out;
	}

	/** Every class named in a class file's constant pool. */
	private static Set<String> references(byte[] cls) {
		ClassReader r = new ClassReader(cls);
		char[] buf = new char[r.getMaxStringLength()];
		Set<String> names = new TreeSet<>();
		for (int i = 1; i < r.getItemCount(); i++) {
			int at = r.getItem(i);
			if (at > 0 && cls[at - 1] == 7) names.add(r.readUTF8(at, buf));
		}
		return names;
	}

	private static List<String> repoFiles(Path repo) throws IOException, InterruptedException {
		Process p = new ProcessBuilder("git", "ls-files", "--cached", "--others", "--exclude-standard")
				.directory(repo.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
		List<String> names = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
		if (p.waitFor() != 0) throw new IOException("git ls-files failed");
		return names;
	}

	private static byte[] read(ZipFile z, ZipEntry e) throws IOException {
		try (InputStream in = z.getInputStream(e)) {
			return in.readAllBytes();
		}
	}

	static String hash(byte[] data) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
