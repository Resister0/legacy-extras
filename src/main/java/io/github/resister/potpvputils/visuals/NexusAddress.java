package io.github.resister.potpvputils.visuals;

import java.util.Locale;
import java.util.Set;

// The server addresses the block-hit sprint reset works on (Nexus Players' own servers only). No Minecraft classes, so
// it's unit-tested on its own.
public final class NexusAddress {

	private static final Set<String> HOSTS = Set.of("nexusplayers.net", "mc.nexusplayers.net");

	private NexusAddress() {
	}

	// "MC.NexusPlayers.net:25565" -> true; any port, any case, a dot at the end is fine. Nothing else counts (no other
	// subdomains, no IP addresses).
	public static boolean is(String address) {
		if (address == null) return false;
		String a = address.trim().toLowerCase(Locale.ROOT);
		if (a.startsWith("[")) return false; // an IPv6 address
		int colon = a.lastIndexOf(':');
		if (colon >= 0) {
			String port = a.substring(colon + 1);
			if (!port.matches("\\d{1,5}")) return false;
			a = a.substring(0, colon);
		}
		while (a.endsWith(".")) a = a.substring(0, a.length() - 1);
		return HOSTS.contains(a);
	}
}
