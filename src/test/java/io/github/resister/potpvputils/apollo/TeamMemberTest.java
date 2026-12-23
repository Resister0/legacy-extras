package io.github.resister.potpvputils.apollo;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

// The bytes were made with Lunar's own apollo-protos 0.2.7 (Any.pack(...)), not with our code.
class TeamMemberTest {

	private static final String UPDATE = "0a47747970652e676f6f676c65617069732e636f6d2f6c756e6172636c69656e742e61706f6c6c6f2e7465616d2e76312e5570646174655465616d4d656d626572734d657373616765128c010a210a1209a9354d8163a1fb101133788b540412f3b4220b08c1feaff9ffffffffff010a670a1209664a159f997dc7f711190df31ea5c47da81a220a05776f726c641100000000000029c0190000000000905140210000000000cc7240220b08b48cdbffffffffffff012a207b2274657874223a2253616e697479222c22636f6c6f72223a22676f6c64227d";
	private static final String RESET = "0a46747970652e676f6f676c65617069732e636f6d2f6c756e6172636c69656e742e61706f6c6c6f2e7465616d2e76312e52657365745465616d4d656d626572734d657373616765";

	private static Proto value(String hex, String type) {
		Proto any = new Proto(HexFormat.of().parseHex(hex));
		String url = null;
		Proto value = new Proto(new byte[0]);
		while (any.more()) {
			int t = any.tag();
			if (t >>> 3 == 1) url = any.string();
			else if (t >>> 3 == 2) value = any.message();
			else any.skip(t & 7);
		}
		assertEquals("type.googleapis.com/lunarclient.apollo.team.v1." + type, url);
		return value;
	}

	@Test
	void readsLunarsOwnMessage() {
		List<TeamMember> team = TeamMember.parse(value(UPDATE, "UpdateTeamMembersMessage"));
		assertEquals(2, team.size());
		TeamMember near = team.get(0), far = team.get(1);
		assertEquals(UUID.fromString("10fba163-814d-35a9-b4f3-1204548b7833"), near.id());
		assertEquals(0xFF2BFF41, near.color());
		assertFalse(near.located());
		assertNull(near.nameJson());
		assertEquals(UUID.fromString("f7c77d99-9f15-4a66-a87d-c4a51ef30d19"), far.id());
		assertEquals(0xFFF6C634, far.color());
		assertTrue(far.located());
		assertEquals("world", far.world());
		assertEquals(-12.5, far.x());
		assertEquals(70.25, far.y());
		assertEquals(300.75, far.z());
		assertEquals("{\"text\":\"Sanity\",\"color\":\"gold\"}", far.nameJson());
	}

	@Test
	void badLengthsStopTheReaderInsteadOfTurningItBack() {
		// field 2 with a length of -11 (it would land on its own tag again), and one longer than the message
		for (String hex : new String[] {"12f5ffffffffffffffff01", "127f00", "0a7f00"}) {
			assertThrows(IllegalStateException.class, () -> TeamMember.parse(new Proto(HexFormat.of().parseHex(hex))), hex);
		}
	}

	@Test
	void emptyAndBrokenMembers() {
		assertTrue(TeamMember.parse(value(RESET, "ResetTeamMembersMessage")).isEmpty());
		assertTrue(TeamMember.parse(new Proto(new byte[0])).isEmpty()); // an update with nobody in it
		assertTrue(TeamMember.parse(new Proto(new byte[] {0x0A, 0x00})).isEmpty()); // a member without a uuid
		TeamMember plain = TeamMember.parse(new Proto(HexFormat.of().parseHex("0a140a120901000000000000001102000000000000" + "00"))).get(0);
		assertEquals(new UUID(1, 2), plain.id());
		assertEquals(TeamMember.DEFAULT_COLOR, plain.color()); // no colour sent: green
	}
}
