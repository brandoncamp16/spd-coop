package spdcoop.controller.sdl;

import com.sun.jna.Library;
import com.sun.jna.Native;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

/** Unpacks SDL for this computer from our jar and loads it, and what it needs for the newest controllers. The build puts them there. */
final class SdlLibrary {
	private SdlLibrary() {}

	static Sdl3 load() throws IOException {
		String own = System.getProperty("spdcoop.sdl"); // another copy, for testing
		Path file = own != null ? Path.of(own) : unpack();
		usb();
		return Native.load(file.toAbsolutePath().toString(), Sdl3.class, Map.of(Library.OPTION_STRING_ENCODING, "UTF-8"));
	}

	/** SDL asks for libusb by its name alone, and gets the one that is loaded already. Everything but a Switch 2 controller works without. */
	private static void usb() {
		if (!System.getProperty("os.name").startsWith("Windows")) return; // Linux has its own, and a Mac does without
		try {
			System.load(copy("windows-x64/libusb-1.0.dll").toString());
		} catch (IOException | LinkageError e) {
			System.out.println("Controllers: no libusb, so no Switch 2 controllers: " + e);
		}
	}

	private static Path unpack() throws IOException {
		String os = System.getProperty("os.name").toLowerCase(Locale.ROOT), arch = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
		return copy(name(os, arch));
	}

	static String name(String os, String arch) throws IOException {
		boolean intel = arch.equals("amd64") || arch.equals("x86_64");
		if (os.startsWith("mac") && (intel || arch.equals("aarch64"))) return intel ? "mac-x64/libSDL3.dylib" : "mac-arm64/libSDL3.dylib";
		if (intel && os.startsWith("windows")) return "windows-x64/SDL3.dll";
		if (intel && os.startsWith("linux")) return "linux-x64/libSDL3.so";
		throw new IOException("no SDL for " + os + " on " + arch);
	}

	private static Path copy(String name) throws IOException {
		byte[] data;
		try (InputStream in = SdlLibrary.class.getResourceAsStream("/spdcoop/sdl/" + name)) {
			if (in == null) throw new IOException(name + " is missing from the mod");
			data = in.readAllBytes();
		}
		// Beside the game, where the next start finds it again.
		Path to = Path.of("native").resolve(name).toAbsolutePath();
		try {
			if (Files.exists(to) && Arrays.equals(Files.readAllBytes(to), data)) return to;
			Files.createDirectories(to.getParent());
			return Files.write(to, data);
		} catch (IOException e) { // the game's folder may be read-only
			return Files.write(Files.createTempDirectory("spdcoop").resolve(to.getFileName()), data);
		}
	}
}
