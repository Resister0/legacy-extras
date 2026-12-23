package io.github.resister.potpvputils.apollo;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HexFormat;

import org.junit.jupiter.api.Test;

// Fields the mod doesn't know are skipped by their exact length, so what comes after them is still read
class ProtoTest {

	private static long afterSkipping(String hex) {
		Proto m = new Proto(HexFormat.of().parseHex(hex));
		while (m.more()) {
			int t = m.tag();
			if (t >>> 3 == 4) {
				long v = m.varint();
				assertFalse(m.more(), "nothing left over");
				return v;
			}
			m.skip(t & 7);
		}
		return fail("the field after the skipped one was never reached");
	}

	@Test
	void aSkippedTextOrMessageEndsWhereItEnds() {
		assertEquals(7, afterSkipping("4a03" + "616263" + "2007")); // field 9 "abc", then field 4 = 7
		// field 10, a message whose last byte looks like a tag, then field 4 = 7
		assertEquals(7, afterSkipping("5206" + "0a0201200802" + "2007"));
		assertEquals(7, afterSkipping("4a00" + "2007")); // an empty one
		// a text longer than 127 bytes: its length takes two bytes
		assertEquals(7, afterSkipping("4a8201" + "20".repeat(130) + "2007"));
	}

	@Test
	void theOtherKindsAreSkippedToo() {
		assertEquals(7, afterSkipping("489601" + "49" + "0102030405060708" + "4d" + "01020304" + "2007"));
	}
}
