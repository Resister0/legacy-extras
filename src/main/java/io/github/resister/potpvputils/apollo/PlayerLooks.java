package io.github.resister.potpvputils.apollo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Team;

// How the server wants single players to look (Lunar's Glow, Colored Fire and Nametag modules):
//   Glow: the spectral arrow outline in any colour, or the scoreboard team's when none is sent.
//   Colored Fire: the flames on a burning player (FireTextures).
//   Nametag: the lines over the head instead of the name; the first one is closest to the head. The name can also be forced
//   to show or hide, whatever the scoreboard team says.
// Apollo calls handle/reset, the EntityRenderer mixins ask. All on the game thread.
public final class PlayerLooks {

	// ---------- the mod's settings ----------

	private static boolean glowOn() {
		return PotPvPUtils.config != null && PotPvPUtils.config.apolloGlow && !PolyPlus.showsPlayerLooks();
	}

	private static boolean fireOn() {
		return PotPvPUtils.config != null && PotPvPUtils.config.apolloFire;
	}

	private static boolean nametagsOn() {
		return PotPvPUtils.config != null && PotPvPUtils.config.apolloNametags && !PolyPlus.showsPlayerLooks();
	}

	// ---------- what the server said ----------

	private record Nametag(List<Component> lines, int visibility) {
	}

	private static final int TEAM_COLOR = 0; // glow without a colour
	private static final int MAX_PLAYERS = 2000; // a broken or hostile server can't fill the memory

	private static final Map<UUID, Integer> GLOW = new HashMap<>();
	private static final Map<UUID, Integer> FIRE = new HashMap<>();
	private static final Map<UUID, Nametag> NAMETAGS = new HashMap<>();

	private PlayerLooks() {
	}

	// true: it was one of ours
	static boolean handle(String type, Proto value) {
		switch (type) {
			case "glow.v1.ResetGlowEffectsMessage" -> GLOW.clear();
			case "coloredfire.v1.ResetColoredFiresMessage" -> FIRE.clear();
			case "nametag.v1.ResetNametagsMessage" -> NAMETAGS.clear();
			case "glow.v1.OverrideGlowEffectMessage", "glow.v1.ResetGlowEffectMessage", "coloredfire.v1.OverrideColoredFireMessage",
				"coloredfire.v1.ResetColoredFireMessage", "nametag.v1.OverrideNametagMessage", "nametag.v1.ResetNametagMessage" -> one(type, PlayerMessage.parse(value));
			default -> {
				return false;
			}
		}
		return true;
	}

	private static void one(String type, PlayerMessage m) {
		if (m == null) return;
		switch (type) {
			case "glow.v1.OverrideGlowEffectMessage" -> put(GLOW, m.id(), m.color() == null ? TEAM_COLOR : m.color());
			case "glow.v1.ResetGlowEffectMessage" -> GLOW.remove(m.id());
			case "coloredfire.v1.OverrideColoredFireMessage" -> {
				if (m.color() == null) FIRE.remove(m.id());
				else put(FIRE, m.id(), m.color());
			}
			case "coloredfire.v1.ResetColoredFireMessage" -> FIRE.remove(m.id());
			case "nametag.v1.OverrideNametagMessage" -> {
				List<Component> lines = new ArrayList<>();
				for (String json : m.lines()) {
					Component line = readLine(json);
					if (line != null) lines.add(line);
				}
				put(NAMETAGS, m.id(), new Nametag(List.copyOf(lines), m.visibility()));
			}
			default -> NAMETAGS.remove(m.id());
		}
	}

	private static <T> void put(Map<UUID, T> map, UUID id, T value) {
		if (map.size() < MAX_PLAYERS || map.containsKey(id)) map.put(id, value);
	}

	static void reset() {
		GLOW.clear();
		FIRE.clear();
		NAMETAGS.clear();
	}

	static Component readLine(String json) {
		try {
			return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElse(null);
		} catch (RuntimeException e) {
			return null; // not valid JSON
		}
	}

	// ---------- what the renderer asks (each frame, each entity) ----------

	// The outline colour for this entity; `now` is what the game itself wants (0 = none)
	public static int outline(Entity entity, int now) {
		if (GLOW.isEmpty() || !(entity instanceof Player) || !glowOn()) return now;
		Integer color = GLOW.get(entity.getUUID());
		if (color == null) return now;
		return color == TEAM_COLOR ? entity.getTeamColor() | 0xFF000000 : color;
	}

	// The colour of the flames, 0 = the normal ones
	public static int fire(Entity entity) {
		if (FIRE.isEmpty() || !(entity instanceof Player) || !fireOn()) return 0;
		return FIRE.getOrDefault(entity.getUUID(), 0);
	}

	// The lines instead of the name, closest to the head first; null = the normal name.
	// `shown` is the name the game would draw. Other mods can put an icon after it (voice chat): that is kept, after the line with
	// the player's name.
	public static List<Component> nametag(Entity entity, Component shown) {
		if (NAMETAGS.isEmpty() || !(entity instanceof Player player) || !nametagsOn()) return null;
		Nametag tag = NAMETAGS.get(entity.getUUID());
		if (tag == null || tag.lines().isEmpty()) return null;
		Component added = added(player.getDisplayName(), shown);
		if (added == null) return tag.lines();
		List<Component> lines = new ArrayList<>(tag.lines());
		String name = player.getGameProfile().name();
		int at = 0;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).getString().contains(name)) {
				at = i;
				break;
			}
		}
		lines.set(at, Component.empty().append(lines.get(at)).append(added));
		return lines;
	}

	// What another mod put behind the name (its last part), or null
	private static Component added(Component plain, Component shown) {
		if (plain == null || shown == null || shown.getSiblings().size() <= plain.getSiblings().size()) return null;
		return shown.getString().startsWith(plain.getString()) ? shown.getSiblings().getLast() : null;
	}

	// Visibility over the scoreboard team's: the server's "shown" counts as "always", "hidden" as "never"
	public static Team.Visibility visibility(Entity entity, Team.Visibility original) {
		return override(entity) == PlayerMessage.SHOWN ? Team.Visibility.ALWAYS : original;
	}

	public static boolean hidden(Entity entity) {
		return override(entity) == PlayerMessage.HIDDEN;
	}

	private static int override(Entity entity) {
		if (NAMETAGS.isEmpty() || !(entity instanceof Player) || !nametagsOn()) return 0;
		Nametag tag = NAMETAGS.get(entity.getUUID());
		return tag == null ? 0 : tag.visibility();
	}
}
