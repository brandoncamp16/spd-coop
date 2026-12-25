package spdcoop.controller.sdl;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class SdlLibraryTest {
	/** Every system that has a name for its library also has the library in the mod. */
	@Test void theBuildPutsThemThere() throws IOException {
		for (String[] s : new String[][] {{"windows 11", "amd64"}, {"linux", "amd64"}, {"mac os x", "x86_64"}, {"mac os x", "aarch64"}})
			assertNotNull(SdlLibrary.class.getResource("/spdcoop/sdl/" + SdlLibrary.name(s[0], s[1])), s[0] + " " + s[1]);
		assertThrows(IOException.class, () -> SdlLibrary.name("linux", "aarch64"));
	}
}
