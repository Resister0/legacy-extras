package io.github.resister.potpvputils.visuals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NexusAddressTest {

	@Test
	void onlyTheTwoNexusAddresses() {
		assertTrue(NexusAddress.is("nexusplayers.net"));
		assertTrue(NexusAddress.is("mc.nexusplayers.net"));
		assertTrue(NexusAddress.is("MC.NexusPlayers.NET"));
		assertTrue(NexusAddress.is("nexusplayers.net:25565"));
		assertTrue(NexusAddress.is("mc.nexusplayers.net:25577"));
		assertTrue(NexusAddress.is(" nexusplayers.net. "));
	}

	@Test
	void nothingElse() {
		assertFalse(NexusAddress.is(null));
		assertFalse(NexusAddress.is(""));
		assertFalse(NexusAddress.is("play.nexusplayers.net"));
		assertFalse(NexusAddress.is("nexusplayers.net.evil.com"));
		assertFalse(NexusAddress.is("evilnexusplayers.net"));
		assertFalse(NexusAddress.is("nexusplayers.network"));
		assertFalse(NexusAddress.is("nexusplayers.net:abc"));
		assertFalse(NexusAddress.is("127.0.0.1"));
		assertFalse(NexusAddress.is("[::1]:25565"));
	}
}
