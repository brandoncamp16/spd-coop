package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.watabou.noosa.Game;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.List;
import spdcoop.base.tutorial.Practice;
import spdcoop.net.Codec;
import spdcoop.net.Message;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.server.ws.WsConnection;

/**
 * The way into a game: connects in the background, waits in the host's lobby, and hands the connection to
 * {@link NetGame} with the first floor. The windows that show it call {@link #update} on every frame.
 */
final class Arrival {
	interface Connector { WsConnection connect() throws IOException; }

	/** How the game marks the colour of a line. */
	private static final String MARK = "^(\\+\\+|--|\\*\\*|@@) ";
	private static final long ANSWER_MS = 15_000, PING_MS = 2_000;

	private final HeroClass cls;
	private final String name;
	private final List<String> greetings;
	private final Thread worker;
	private int playerId, heroId;
	private boolean welcomed, entering, gaveUp;
	/** Since when an answer is due, or 0 while none is. */
	private long since;
	private Messages.Party party;
	private String problem;
	/** Written by the worker, read by the drawing thread. */
	private volatile WsConnection conn;
	private volatile String failed;
	private volatile boolean done;

	/** The one under way, for its window to find again after the screen was made anew. */
	private static Arrival open;

	static Arrival open() {
		if (open == null || open.done) throw new IllegalStateException("nobody is on the way");
		return open;
	}

	Arrival(Connector how, String name, String password, HeroClass cls, List<String> greetings) { this(how, name, password, cls, greetings, Identity.token()); }

	/** {@code token} is what the host knows this player by when they come back. */
	Arrival(Connector how, String name, String password, HeroClass cls, List<String> greetings, String token) {
		open = this;
		this.cls = cls;
		this.name = name;
		this.greetings = greetings;
		ChatLog.clear();
		worker = new Thread(() -> {
			try {
				WsConnection c = how.connect();
				c.send(Codec.encode(new Messages.Hello(Protocol.VERSION, Game.version, name, password, cls.name(), token)));
				conn = c;
				if (done) c.close(1000, "cancelled");
				// Here rather than in update(), which a minimised window does not call.
				while (!done && !c.closed()) {
					Thread.sleep(PING_MS);
					if (!done) c.send(Codec.encode(new Messages.Ping(System.currentTimeMillis())));
				}
			} catch (IOException e) {
				if (conn == null) failed = explain(e); // else update() sees that it is closed
			} catch (InterruptedException e) {
				// not needed any more
			}
		}, "net-connect");
		worker.setDaemon(true);
		worker.start();
	}

	static String explain(IOException e) {
		if (e instanceof UnknownHostException) return "There is no computer with that address.";
		if (e instanceof ConnectException) return "No game is running at that address.";
		if (e instanceof SocketTimeoutException) return "The host did not answer.";
		return e.getMessage() == null ? "Could not connect." : e.getMessage();
	}

	/** Reads what the host said. True once the game has begun, or will not: see {@link #problem}. */
	boolean update() {
		if (done) return true;
		if (failed != null) return fail(failed);
		WsConnection c = conn;
		if (c == null) return false;
		if (since == 0 && party == null) since = System.currentTimeMillis();
		boolean closed = c.closed(); // looked at first, so that the last messages still count
		try {
			// One at a time: what follows the snapshot belongs to the game.
			for (byte[] b; (b = c.poll()) != null; ) {
				Message m = Codec.decode(b);
				if (m instanceof Messages.Refuse r) return fail(r.reason());
				if (m instanceof Messages.Party p) {
					// Here rather than in the dungeon only: whoever waits for friends has to tell them the address.
					if (party == null) for (String g : greetings) ChatLog.add("", g);
					party = p;
					// Everybody left the dungeon just before this player went down.
					if (p.waiting() && !welcomed) entering = false;
					if (!entering) since = 0;
				} else if (m instanceof Messages.ChatMessage x) {
					ChatLog.add(x.name(), x.text());
				} else if (m instanceof Messages.Event e && e.event() instanceof Messages.Text t) {
					ChatLog.add("", t.text().replaceFirst(MARK, ""));
				} else if (m instanceof Messages.Welcome w) {
					heroId = w.heroId();
					playerId = w.playerId();
					welcomed = true;
				} else if (m instanceof Messages.Snapshot s && welcomed) {
					done = true;
					NetGame.start(c, playerId, heroId, s, cls, Practice.on() ? List.of() : greetings); // those of the tutorial are about the lobby
					worker.interrupt();
					return true;
				}
			}
		} catch (IOException | RuntimeException e) {
			Game.reportException(e);
			return fail("The host's game could not be loaded.");
		}
		if (closed) return fail(c.closeReason().isEmpty() ? "The host closed the connection." : c.closeReason());
		if (since > 0 && System.currentTimeMillis() - since > ANSWER_MS) return fail("The host did not answer.");
		return false;
	}

	/** Who is in the game that the player waits for, as far as is known. */
	static List<Messages.Party.Member> people() { return open == null || open.party == null ? List.of() : open.party.members(); }

	/** Everyone in the game and in its lobby, this player too, or null until the host has let them in. */
	Messages.Party party() { return party; }

	boolean isMe(Messages.Party.Member m) { return m.name().equalsIgnoreCase(name.strip()); }

	/** Why it did not work, or null. */
	String problem() { return problem; }

	void enter() {
		if (entering || conn == null) return;
		entering = true;
		since = System.currentTimeMillis();
		send(new Messages.Order(Messages.Order.ENTER, ""));
	}

	/** Starts the game for everyone who waits. The host does nothing if somebody is not ready after all. */
	void start() { send(new Messages.Order(Messages.Order.ENTER, "")); }

	void ready(boolean is) { send(new Messages.Order(is ? Messages.Order.READY : Messages.Order.NOT_READY, "")); }

	/** Whether this player hosts the game, or is an operator of the server. */
	boolean op() { return party != null && party.members().stream().anyMatch(m -> isMe(m) && m.op()); }

	/** Sends somebody away. The host only does it for an operator. */
	void kick(String name) { send(new Messages.Order(Messages.Order.KICK, name)); }

	boolean entering() { return entering; }

	void send(Message m) {
		try {
			conn.send(Codec.encode(m));
		} catch (IOException e) {
			// update() sees that it is closed
		}
	}

	private boolean fail(String why) {
		problem = why;
		giveUp();
		return true;
	}

	/** Whether this came to nothing, because of the {@link #problem} or because the player did not want to go on. */
	boolean gaveUp() { return gaveUp; }

	void giveUp() {
		if (done) return;
		done = gaveUp = true;
		worker.interrupt();
		if (conn != null) conn.close(1000, "cancelled");
		HostProcess.stop();
		LocalPlayers.mod.stop();
	}
}
