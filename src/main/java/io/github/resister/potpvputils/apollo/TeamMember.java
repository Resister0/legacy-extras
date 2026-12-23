package io.github.resister.potpvputils.apollo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// One teammate from Lunar's team.v1.UpdateTeamMembersMessage (field numbers from Lunar's apollo-protos 0.2.7):
//   UpdateTeamMembersMessage: 1 = members (repeated TeamMember), always the whole team. ResetTeamMembersMessage: no fields.
//   TeamMember: 1 player_uuid {1 high64, 2 low64: fixed64}, 3 location {1 world, 2 x, 3 y, 4 z: double},
//               4 marker_color {1 = ARGB int32}, 5 adventure_json_player_name (string). 2 = an old name format, not read.
// Servers leave location and name out while the teammate is close enough for the game to know where they are.
// No Minecraft classes, so it's unit-tested on its own.
record TeamMember(UUID id, String nameJson, int color, boolean located, String world, double x, double y, double z) {

	// When the server sends no colour: the green Lunar uses for teammates on Hypixel
	static final int DEFAULT_COLOR = 0xFF2BFF41;
	// More than any real team; a broken or hostile server can't fill the memory
	static final int MAX = 256;

	static List<TeamMember> parse(Proto m) {
		List<TeamMember> out = new ArrayList<>();
		while (m.more()) {
			int t = m.tag();
			if (t >>> 3 == 1 && (t & 7) == 2) {
				TeamMember member = one(m.message());
				if (member != null && out.size() < MAX) out.add(member);
			} else {
				m.skip(t & 7);
			}
		}
		return out;
	}

	private static TeamMember one(Proto m) {
		UUID id = null;
		String name = null, world = null;
		int color = DEFAULT_COLOR;
		boolean located = false;
		double x = 0, y = 0, z = 0;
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
				case 3 << 3 | 2 -> {
					located = true;
					Proto l = m.message();
					while (l.more()) {
						int lt = l.tag();
						switch (lt) {
							case 1 << 3 | 2 -> world = l.string();
							case 2 << 3 | 1 -> x = Double.longBitsToDouble(l.fixed64());
							case 3 << 3 | 1 -> y = Double.longBitsToDouble(l.fixed64());
							case 4 << 3 | 1 -> z = Double.longBitsToDouble(l.fixed64());
							default -> l.skip(lt & 7);
						}
					}
				}
				case 4 << 3 | 2 -> {
					Proto c = m.message();
					while (c.more()) {
						int ct = c.tag();
						if (ct == (1 << 3)) color = (int) c.varint();
						else c.skip(ct & 7);
					}
				}
				case 5 << 3 | 2 -> name = m.string();
				default -> m.skip(t & 7);
			}
		}
		if (id == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return null;
		if (color >>> 24 == 0) color |= 0xFF000000;
		return new TeamMember(id, name, color, located, world, x, y, z);
	}
}
