package io.github.resister.potpvputils.apollo;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

// Tiny protobuf reader (enough for Lunar's Apollo messages): varint, zigzag sint32, fixed64, length-delimited.
final class Proto {

	private final byte[] b;
	private int p;
	private final int end;

	Proto(byte[] b) {
		this(b, 0, b.length);
	}

	private Proto(byte[] b, int off, int len) {
		this.b = b;
		this.p = off;
		this.end = off + len;
	}

	boolean more() {
		return p < end;
	}

	int tag() {
		return (int) varint();
	}

	long varint() {
		long r = 0;
		for (int s = 0; s < 64; s += 7) {
			byte x = b[p++];
			r |= (long) (x & 0x7F) << s;
			if ((x & 0x80) == 0) return r;
		}
		throw new IllegalStateException("bad varint");
	}

	int sint32() {
		int n = (int) varint();
		return (n >>> 1) ^ -(n & 1);
	}

	long fixed64() {
		long r = 0;
		for (int i = 0; i < 8; i++) r |= (long) (b[p++] & 0xFF) << (8 * i);
		return r;
	}

	// A length that doesn't fit in what's left is broken data. (A negative one used to move the reader back: an endless loop.)
	private int length() {
		long n = varint();
		if (n < 0 || n > end - p) throw new IllegalStateException("bad length");
		return (int) n;
	}

	byte[] bytes() {
		int n = length();
		byte[] o = Arrays.copyOfRange(b, p, p + n);
		p += n;
		return o;
	}

	String string() {
		return new String(bytes(), StandardCharsets.UTF_8);
	}

	Proto message() {
		int n = length();
		Proto m = new Proto(b, p, n);
		p += n;
		return m;
	}

	void skip(int wire) {
		switch (wire) {
			case 0 -> varint();
			case 1 -> p += 8;
			case 2 -> {
				int n = length(); // first: "p += length()" takes p from before the length was read, and ends up too early
				p += n;
			}
			case 5 -> p += 4;
			default -> throw new IllegalStateException("bad wire type " + wire);
		}
	}

	// google.protobuf.Duration -> milliseconds
	static long durationMillis(Proto d) {
		long seconds = 0;
		long nanos = 0;
		while (d.more()) {
			int t = d.tag();
			if (t >>> 3 == 1 && (t & 7) == 0) seconds = d.varint();
			else if (t >>> 3 == 2 && (t & 7) == 0) nanos = d.varint();
			else d.skip(t & 7);
		}
		return seconds * 1000 + nanos / 1_000_000;
	}
}
