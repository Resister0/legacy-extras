package io.github.resister.potpvputils.apollo;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

// The bytes were made with Lunar's own apollo-protos 0.2.7, not with our code.
class PlayerMessageTest {

	private static final UUID ID = UUID.fromString("10fba163-814d-35a9-b4f3-1204548b7833");

	private static PlayerMessage parse(String hex) {
		return PlayerMessage.parse(new Proto(HexFormat.of().parseHex(hex)));
	}

	@Test
	void glowAndFire() {
		assertEquals(new PlayerMessage(ID, 0xFF55FFFF, List.of(), 0), parse("0a1209a9354d8163a1fb101133788b540412f3b4120b08ffffd7faffffffffff01"));
		assertEquals(new PlayerMessage(ID, null, List.of(), 0), parse("0a1209a9354d8163a1fb101133788b540412f3b4")); // no colour: the team's
		assertEquals(new PlayerMessage(ID, 0xFF0000FF, List.of(), 0), parse("0a1209a9354d8163a1fb101133788b540412f3b4120b08ff8180f8ffffffffff01"));
		assertEquals(new PlayerMessage(ID, null, List.of(), 0), parse("0a1209a9354d8163a1fb101133788b540412f3b4"));
	}

	@Test
	void nametag() {
		assertEquals(new PlayerMessage(ID, null, List.of("{\"text\":\"[Mates]\"}", "{\"text\":\"Sanity\"}"), PlayerMessage.SHOWN), parse("0a1209a9354d8163a1fb101133788b540412f3b41a127b2274657874223a225b4d617465735d227d1a117b2274657874223a2253616e697479227d2002"));
		assertEquals(new PlayerMessage(ID, null, List.of(), 0), parse("0a1209a9354d8163a1fb101133788b540412f3b412050a034f6c64")); // the old line format isn't read as a colour
	}

	@Test
	void brokenData() {
		assertNull(parse("")); // nobody in it
		// a length of -1 (and one past the end) must be refused; -1 used to move the reader back, an endless loop
		assertThrows(IllegalStateException.class, () -> parse("0affffffffffffffffff01"));
		assertThrows(IllegalStateException.class, () -> parse("0a7f00"));
		assertThrows(IllegalStateException.class, () -> new Proto(HexFormat.of().parseHex("ffffffffffffffffff01")).skip(2));
	}
}
