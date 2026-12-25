package spdcoop.client;

import com.watabou.utils.GameSettings;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Tells a host that this is the same player as last time, so that nobody else gets their hero. Made
 * up once for this installation and kept with the game's own settings.
 */
public final class Identity {
	private static final String TOKEN = "spdcoop_token";

	private Identity() {}

	/** What the further players on this computer make their secrets of. This one stays with the first. */
	public static String shared() { return digest(token() + " splitscreen"); }

	private static String digest(String of) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(of.getBytes(StandardCharsets.UTF_8)), 0, 16);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** A further player on this computer has one for each name, so that a hero is theirs again whatever their number is this time. */
	public static String of(String shared, String name) { return digest(shared + " " + name.strip().toLowerCase(Locale.ROOT)); }

	static String token() {
		String further = LocalPlayers.mod.token();
		if (further != null) return further;
		String t = GameSettings.getString(TOKEN, "");
		if (!t.isEmpty()) return t;
		byte[] b = new byte[16];
		new SecureRandom().nextBytes(b);
		t = HexFormat.of().formatHex(b);
		GameSettings.put(TOKEN, t);
		return t;
	}
}
