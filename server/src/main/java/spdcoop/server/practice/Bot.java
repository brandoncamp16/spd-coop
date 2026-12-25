package spdcoop.server.practice;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.watabou.noosa.Game;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.AttackMode;
import spdcoop.net.Codec;
import spdcoop.net.Message;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.server.ws.WsConnection;

/** A player that nobody plays. It joins over the network like everyone else, and can do nothing that a player could not. */
final class Bot {
	private static final long PING_MS = 2_000;

	final String name;
	private final HeroClass cls;
	private WsConnection conn;
	private long pingAt;
	private boolean asked, inside;
	/** What somebody else wrote last, or null. */
	String heard;

	Bot(String name, HeroClass cls) {
		this.name = name;
		this.cls = cls;
	}

	void join(int port, String password) {
		try {
			conn = WsConnection.connect("127.0.0.1", port, 5_000);
			send(new Messages.Hello(Protocol.VERSION, Game.version, name, password, cls.name(), "bot " + name));
		} catch (IOException e) {
			Game.reportException(e);
		}
	}

	/** Reads what the host said, as a silent player is dropped and a full inbox closes the connection. */
	void frame(long now) {
		if (conn == null) return;
		if (now >= pingAt) {
			pingAt = now + PING_MS;
			send(new Messages.Ping(now));
		}
		List<byte[]> in = new ArrayList<>();
		conn.drain(in);
		for (byte[] b : in) {
			Message m = Codec.decode(b);
			if (m instanceof Messages.Welcome) {
				inside = true;
				send(new Messages.Mode(AttackMode.MANUAL)); // it strikes when the scene says so
			} else if (m instanceof Messages.Snapshot) {
				send(new Messages.Order(Messages.Order.ARRIVED, ""));
			} else if (m instanceof Messages.Party p && !p.waiting() && !inside && !asked) {
				asked = true; // the player did not wait for this one
				send(new Messages.Order(Messages.Order.ENTER, ""));
			} else if (m instanceof Messages.ChatMessage c && !c.name().equals(name)) {
				heard = c.text();
			}
		}
	}

	void ready() { order(Messages.Order.READY); }
	void order(int what) { send(new Messages.Order(what, "")); }
	void say(String line) { send(new Messages.Chat(line)); }

	/** Walks to this cell, attacks what is there, picks it up, or helps up whoever lies there. */
	void act(int cell, int width) { send(new Messages.Act(cell % width, cell / width)); }

	void leave() { if (conn != null) conn.close(1000, "left"); }

	private void send(Message m) {
		if (conn == null) return;
		try {
			conn.send(Codec.encode(m));
		} catch (IOException e) {
			// the host has gone
		}
	}

}
