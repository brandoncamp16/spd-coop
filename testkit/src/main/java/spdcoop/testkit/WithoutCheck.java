package spdcoop.testkit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import spdcoop.loader.Child;
import spdcoop.loader.ModChoice;

/** The game starts with any mod switched off, and with all of them off. */
final class WithoutCheck {
	private static final int AT_ONCE = 3;

	private WithoutCheck() {}

	static void run(ShopkeeperCheck.Report r) {
		List<String> all = ModChoice.running().list().stream().map(m -> m[0]).toList();
		List<String> tries = new ArrayList<>(all);
		tries.add(String.join(",", all));
		for (int i = 0; i < tries.size(); i += AT_ONCE) {
			List<String> some = tries.subList(i, Math.min(tries.size(), i + AT_ONCE));
			some.parallelStream().map(WithoutCheck::start).forEach(t -> {
				synchronized (r) {
					List<String> off = List.of(t.off.split(","));
					boolean gone = t.with != null && off.stream().noneMatch(id -> List.of(t.with.split(",")).contains(id)) && t.with.contains("spdcoop-base");
					r.check("it starts without " + (off.size() > 1 ? "any mod" : t.off), t.code == 0 && gone, "with " + (t.with == null ? "nothing: " + t.last : t.with.replace("spdcoop-", "")));
				}
			});
		}
	}

	private record Try(String off, int code, String with, String last) {}

	private static Try start(String off) {
		try {
			List<String> c = Child.command(false, List.of("-Xmx512m", "-D" + ModChoice.PROPERTY + "=" + off));
			c.addAll(List.of("--headless", "spdcoop.testkit.WithoutMain"));
			Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
			String said = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			int code = p.waitFor();
			String with = said.lines().filter(l -> l.startsWith("WITH ")).map(l -> l.substring(5)).findFirst().orElse(null);
			return new Try(off, code, with, said.lines().filter(l -> l.contains("rror") || l.contains("xception")).limit(4).collect(Collectors.joining(" | ")));
		} catch (IOException | InterruptedException e) {
			return new Try(off, -1, null, e.toString());
		}
	}
}
