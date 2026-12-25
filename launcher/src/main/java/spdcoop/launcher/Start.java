package spdcoop.launcher;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JOptionPane;

/** Starts the release jar: finds a Java that is new enough, unpacks the rest and hands over to it. Written for Java 8, see build.gradle. */
public final class Start {
	private static final int NEEDED = 17;
	/** Set for the second try, so that there is never a third. */
	private static final String AGAIN = "spdcoop.newer";

	private Start() {}

	public static void main(String[] args) throws Exception {
		try {
			File jar = new File(Start.class.getProtectionDomain().getCodeSource().getLocation().toURI());
			if (Javas.major(System.getProperty("java.version")) < NEEDED) {
				newer(jar, args);
				return;
			}
			File home = Folders.home();
			File files = Unpack.ready(jar, new File(home, "bundles"));
			List<URL> lib = new ArrayList<URL>();
			for (File f : new File(files, "lib").listFiles()) lib.add(f.toURI().toURL());
			ClassLoader loader = new URLClassLoader(lib.toArray(new URL[0]), Start.class.getClassLoader());
			Thread.currentThread().setContextClassLoader(loader);
			List<String> all = new ArrayList<String>(Arrays.asList(home.getPath(), files.getPath(), jar.getAbsoluteFile().getParent()));
			all.addAll(Arrays.asList(args));
			loader.loadClass("spdcoop.loader.Launch").getMethod("main", String[].class).invoke(null, (Object) all.toArray(new String[0]));
		} catch (Throwable t) {
			t.printStackTrace();
			Throwable why = t.getCause() != null ? t.getCause() : t;
			say("spd-coop could not start.\n" + why);
			System.exit(1);
		}
	}

	/** Programs that open jars often do it with an old Java, although there is a newer one. */
	private static void newer(File jar, String[] args) throws IOException, InterruptedException {
		File java = Boolean.getBoolean(AGAIN) ? null : Javas.find(NEEDED);
		if (java == null) {
			say("spd-coop needs Java " + NEEDED + " or newer, and this is Java " + System.getProperty("java.version") + ".\n"
					+ "Get it for free at https://adoptium.net, and then open spd-coop again.");
			System.exit(3);
		}
		List<String> c = new ArrayList<String>();
		c.add(java.getPath());
		c.add("-D" + AGAIN + "=true");
		for (String name : System.getProperties().stringPropertyNames())
			if (name.startsWith("spdcoop.") && !name.equals(AGAIN)) c.add("-D" + name + "=" + System.getProperty(name));
		c.add("-jar");
		c.add(jar.getPath());
		c.addAll(Arrays.asList(args));
		System.exit(new ProcessBuilder(c).inheritIO().start().waitFor());
	}

	private static void say(String words) {
		System.err.println(words);
		if (!GraphicsEnvironment.isHeadless() && !Boolean.getBoolean("spdcoop.silent"))
			JOptionPane.showMessageDialog(null, words, "spd-coop", JOptionPane.ERROR_MESSAGE);
	}
}
