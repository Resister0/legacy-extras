package io.github.resister.potpvputils.apollo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// What the server says about one player's looks. Lunar's glow.v1, coloredfire.v1 and nametag.v1 messages all start with the
// player, so one reader does for all of them (field numbers from Lunar's apollo-protos 0.2.7):
//   1 player_uuid {1 high64, 2 low64: fixed64}
//   2 color {1 = ARGB int32} for Override(GlowEffect|ColoredFire)Message; an old line format in OverrideNametagMessage, not read
//   3 adventure_json_lines (repeated string), 4 visibility_override (0/1 none, 2 shown, 3 hidden): OverrideNametagMessage
// No Minecraft classes, so it's unit-tested on its own.
record PlayerMessage(UUID id, Integer color, List<String> lines, int visibility) {

	static final int SHOWN = 2;
	static final int HIDDEN = 3;
	static final int MAX_LINES = 16;

	// null: no player in it
	static PlayerMessage parse(Proto m) {
		UUID id = null;
		Integer color = null;
		List<String> lines = new ArrayList<>();
		int visibility = 0;
		while (m.more()) {
			int t = m.tag();
			switch (t) {
				case 1 << 3 | 2 -> {
					Proto u = m.message();
					long high = 0, low = 0;
					while (u.more()) {
						int ut = u.tag();
						if (ut == (1 << 3 | 1)) high = u.fixed64();
						else if (ut == (2 << 3 | 1)) low = u.fixed64();
						else u.skip(ut & 7);
					}
					id = new UUID(high, low);
				}
				case 2 << 3 | 2 -> {
					Proto c = m.message();
					while (c.more()) {
						int ct = c.tag();
						if (ct == (1 << 3)) color = (int) c.varint() | 0xFF000000;
						else c.skip(ct & 7);
					}
				}
				case 3 << 3 | 2 -> {
					String line = m.string();
					if (lines.size() < MAX_LINES) lines.add(line);
				}
				case 4 << 3 -> visibility = (int) m.varint();
				default -> m.skip(t & 7);
			}
		}
		return id == null ? null : new PlayerMessage(id, color, List.copyOf(lines), visibility);
	}
}
