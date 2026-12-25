package spdcoop.realtime;

import static org.junit.jupiter.api.Assertions.*;

import java.io.DataInputStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class WarmUpTest {
	private static final long LONG = 1L << 40; // takes two places in the file
	private static final double DOUBLE = 0.1234;

	@Test void whatAClassMentions() throws Exception {
		assertTrue(LONG + DOUBLE > 0);
		try (DataInputStream in = new DataInputStream(WarmUpTest.class.getResourceAsStream("WarmUpTest.class"))) {
			List<String> all = WarmUp.mentioned(in);
			assertTrue(all.contains("java/io/DataInputStream"), all.toString());
			assertTrue(all.contains("spdcoop/realtime/WarmUpTest"), all.toString());
		}
	}
}
