package spdcoop.server;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * What whoever runs a server can type, and what they are told. Operators type the same in the chat, with a
 * slash in front. All of it on the host's thread.
 */
final class Console {
	private static final String ANY = "list, rules, say TEXT, kick NAME, save",
			OWN = ", ban NAME, unban NAME, op NAME, deop NAME, ops, release NAME (their hero then goes to whoever next joins under that name)";
	private final GameServer server;
	/** Both null for a game that a player hosts: it has no lists of its own. */
	private final Bans bans;
	private final Ops ops;
	private final Consumer<String> out;

	Console(GameServer server, Path bans, Path ops, Consumer<String> out) {
		this.server = server;
		this.bans = bans == null ? null : new Bans(bans);
		this.ops = ops == null ? null : new Ops(ops);
		this.out = out;
	}

	void tell(String line) { out.accept(line); }

	boolean banned(String address, String owner) { return bans != null && bans.has(address, owner); }

	boolean op(String owner) { return ops != null && ops.has(owner); }

	void run(String line) { run(line, null, out); }

	/** What an operator called {@code by} typed in the chat, or the console where that is null. */
	void run(String line, String by, Consumer<String> out) {
		String[] words = line.strip().split("\\s+", 2);
		String rest = words.length > 1 ? words[1].strip() : "", what = words[0].toLowerCase(java.util.Locale.ROOT);
		if (by != null) tell(by + " typed /" + line.strip());
		if (bans == null && List.of("ban", "unban", "op", "deop", "ops", "release").contains(what)) {
			out.accept("Only a dedicated server has that.");
			return;
		}
		if (by != null && (what.equals("kick") || what.equals("ban")) && Seat.key(rest).equals(Seat.key(by))) {
			out.accept("You cannot remove yourself.");
			return;
		}
		try {
			switch (what) {
				case "" -> { }
				// Where people play from is only for whoever runs the server.
				case "list" -> server.people(by == null).forEach(out);
				case "rules" -> out.accept(Rules.now().words().isEmpty() ? "This game has the usual rules." : "In this game: " + String.join("; ", Rules.now().words()) + ".");
				case "say" -> { if (!rest.isEmpty()) server.announce(rest); }
				case "kick" -> out.accept(server.kick(rest, GameServer.KICKED) == null ? nobody(rest) : rest + " was removed. They can join again.");
				case "ban" -> ban(rest, out);
				case "unban" -> out.accept(bans.remove(rest) ? rest + " may join again." : rest + " is not banned.");
				case "op" -> op(rest, out);
				case "deop" -> {
					boolean was = ops.remove(rest);
					out.accept(was ? rest + " is not an operator any more." : rest + " is not an operator.");
					if (was) server.opsChanged(rest, "You are not an operator any more.");
				}
				case "ops" -> out.accept(ops.names().isEmpty() ? "There are no operators." : "Operators: " + String.join(", ", ops.names()));
				case "release" -> out.accept(server.release(rest) ? "The hero " + rest + " belongs to whoever joins under that name next." : "There is no hero called " + rest + " whose player is away.");
				case "save" -> out.accept(server.saveNow() ? "Saved." : "There is nothing to save, or it did not work.");
				case "stop" -> {
					if (by == null) server.stop();
					else out.accept("Only the server's own console can do that.");
				}
				default -> out.accept("Commands: " + ANY + (bans == null ? "" : OWN) + (by == null ? ", stop" : ""));
			}
		} catch (IOException e) {
			out.accept("The list could not be written: " + e.getMessage());
		} catch (RuntimeException e) {
			e.printStackTrace();
			out.accept("That went wrong: " + e);
		}
	}

	private void op(String name, Consumer<String> out) throws IOException {
		String owner = server.ownerOf(name);
		if (owner == null) out.accept(name.isEmpty() ? "Which player?" : "Nobody called " + name + " has played here.");
		else if (owner.isEmpty()) out.accept(name + " cannot be told apart from others who use that name.");
		else if (ops.has(owner)) out.accept(name + " is an operator already.");
		else {
			ops.add(name, owner);
			out.accept(name + " is an operator now.");
			server.opsChanged(name, "You are an operator now. Type /help in the chat.");
		}
	}

	private void ban(String name, Consumer<String> out) throws IOException {
		GameServer.Gone gone = server.kick(name, "You are banned from this server");
		if (gone == null) {
			out.accept(nobody(name));
			return;
		}
		bans.add(name, gone.address(), gone.owner());
		out.accept(name + " was removed and is banned.");
	}

	private static String nobody(String name) { return name.isEmpty() ? "Which player?" : "Nobody called " + name + " is here."; }
}
