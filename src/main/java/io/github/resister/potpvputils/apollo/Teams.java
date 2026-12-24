package io.github.resister.potpvputils.apollo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.JsonOps;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

// Team Markers: Lunar's "Team View". The server says who is on your team (TeamMember) and in what colour; each of them gets
// an arrow over their head, through walls. Teammates too far away for the game to know them are drawn where the server says
// they are, and show their name when you look at the arrow.
//
// The arrow is measured from Lunar's own picture (apollo docs, modules/team/overview.png): a V pointing down at the player,
// 60 x 40 pixels, both arms at exactly 45 degrees, 13.4 thick with straight cut ends, about 75% opaque.
// Apollo calls handle/reset/draw.
public final class Teams {

	// ---------- the mod's settings ----------

	static boolean enabled() {
		return PotPvPUtils.config != null && PotPvPUtils.config.apolloTeams && !PolyPlus.showsTeams();
	}

	private static float size() {
		return PotPvPUtils.config.apolloTeamSize / 100.0F;
	}

	// ---------- what the server said (game thread) ----------

	private static List<TeamMember> members = List.of();
	private static final Map<UUID, Component> NAMES = new HashMap<>();
	private static final Map<UUID, Track> TRACKS = new HashMap<>();

	// A far teammate's position comes in steps (every tick at best): glide from the last shown spot to the new one over the
	// time between two updates, so the arrow doesn't jump
	private static final class Track {
		Vec3 from, to;
		long start;
		long duration = 50;

		Vec3 at(long now) {
			double f = Math.min(1.0, (now - start) / (double) duration);
			return from.add(to.subtract(from).scale(f));
		}
	}

	private Teams() {
	}

	static void handle(Proto message) {
		List<TeamMember> now = TeamMember.parse(message);
		Map<UUID, Component> names = new HashMap<>();
		Map<UUID, Track> tracks = new HashMap<>();
		long time = System.currentTimeMillis();
		for (TeamMember m : now) {
			Component name = m.nameJson() == null ? NAMES.get(m.id()) : readName(m.nameJson());
			if (name != null) names.put(m.id(), name);
			if (!m.located()) continue;
			Vec3 pos = new Vec3(m.x(), m.y(), m.z());
			Track t = TRACKS.get(m.id());
			if (t == null || t.to.distanceToSqr(pos) > 32 * 32) { // new, or teleported
				t = new Track();
				t.from = t.to = pos;
				t.start = time;
			} else if (!t.to.equals(pos)) {
				Vec3 shown = t.at(time);
				t.duration = Math.max(50, Math.min(1000, time - t.start));
				t.from = shown;
				t.to = pos;
				t.start = time;
			}
			tracks.put(m.id(), t);
		}
		NAMES.clear();
		NAMES.putAll(names);
		TRACKS.clear();
		TRACKS.putAll(tracks);
		members = now;
	}

	static void reset() {
		members = List.of();
		NAMES.clear();
		TRACKS.clear();
	}

	private static Component readName(String json) {
		try {
			return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElse(null);
		} catch (RuntimeException e) {
			return null; // not valid JSON: the tab list name is used
		}
	}

	// ---------- drawing (each frame) ----------

	// Lunar's arrow: arm length and thickness along the 45 degree lines, for a V that is 1 wide
	private static final float ARM = (float) (Math.sqrt(2) / 2);
	private static final float THICK = ARM * 19 / 60;
	private static final float OPACITY = 0.75F;
	// Width in blocks and height of its tip over the head, both from the same picture
	private static final float WIDTH = 0.42F;
	private static final double ABOVE_HEAD = 0.9;
	// Far away it stops shrinking at this many GUI pixels
	private static final float MIN_PIXELS = 9;
	private static final int FULL_BRIGHT = 0xF000F0;

	static void draw(CameraRenderState camera, PoseStack pose, SubmitNodeCollector out, String world) {
		if (members.isEmpty() || !enabled()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || camera == null || !camera.initialized || camera.pos == null || camera.orientation == null) return;
		long now = System.currentTimeMillis();
		float m11 = camera.projectionMatrix != null ? camera.projectionMatrix.m11() : 1.0F;
		// World size of one GUI pixel, 1 block away
		float pixelAt1 = 2.0F / (m11 * Math.max(1, mc.getWindow().getGuiScaledHeight()));
		Vector3f look = camera.orientation.transform(new Vector3f(0, 0, -1));

		for (TeamMember m : members) {
			if (m.id().equals(mc.player.getUUID())) continue;
			Player player = mc.level.getPlayerByUUID(m.id());
			if (player != null && player == mc.getCameraEntity()) continue; // spectating them in first person
			Vec3 tip;
			if (player != null) {
				float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(player));
				tip = player.getPosition(partial).add(0, player.getBbHeight() + ABOVE_HEAD, 0);
			} else {
				Track t = TRACKS.get(m.id());
				if (t == null || world != null && m.world() != null && !m.world().isEmpty() && !m.world().equals(world)) continue;
				tip = t.at(now).add(0, 1.8 + ABOVE_HEAD, 0);
			}
			Vec3 d = tip.subtract(camera.pos);
			double distance = d.length();
			if (distance < 0.1) continue;
			// Far ones are drawn at 64 blocks in the same direction, as big as they'd look (like the waypoints)
			double k = distance > 64 ? 64 / distance : 1;
			float pixel = (float) (pixelAt1 * distance * k);
			float width = Math.max(WIDTH * (float) k, MIN_PIXELS * pixel) * size();

			pose.pushPose();
			pose.translate(d.x * k, d.y * k, d.z * k);
			pose.mulPose(new Matrix4f().rotation(camera.orientation));
			int argb = withAlpha(m.color(), OPACITY);
			pose.pushPose();
			// Turned 45 degrees both arms are plain rectangles from the tip: one along x, one along y, without overlap
			// (an overlap would show as a darker square, since the arrow is see-through)
			// Y points down like in a GUI: these quads are only visible from that side.
			pose.scale(width, -width, width);
			pose.mulPose(new Matrix4f().rotationZ((float) Math.PI * 1.25F));
			rect(out, pose, 0, 0, ARM, THICK, argb);
			rect(out, pose, 0, THICK, THICK, ARM, argb);
			pose.popPose();

			if (player == null && aimedAt(look, d, distance, width / k)) {
				Component name = nameOf(mc, m);
				if (name != null) {
					pose.scale(pixel, -pixel, pixel);
					int w = mc.font.width(name);
					out.submitTextBackground(pose, -w / 2.0F - 2, 3, w / 2.0F + 2, 14, 0x60000000, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
					// order(1): after the boxes, which are drawn in a batch of their own
					out.order(1).submitText(pose, -w / 2.0F, 5, name.getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT, 0xFFFFFFFF, 0, 0);
				}
			}
			pose.popPose();
		}
	}

	private static void rect(SubmitNodeCollector out, PoseStack pose, float x1, float y1, float x2, float y2, int argb) {
		out.submitTextBackground(pose, x1, y1, x2, y2, argb, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
	}

	// Crosshair on (or right next to) the arrow
	private static boolean aimedAt(Vector3f look, Vec3 d, double distance, double width) {
		double cos = (look.x * d.x + look.y * d.y + look.z * d.z) / distance;
		return cos > 0 && Math.sqrt(Math.max(0, 1 - cos * cos)) * distance < width * 1.5;
	}

	private static Component nameOf(Minecraft mc, TeamMember m) {
		Component name = NAMES.get(m.id());
		if (name != null) return name;
		PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(m.id());
		return info == null ? null : Component.literal(info.getProfile().name());
	}

	private static int withAlpha(int argb, float factor) {
		return Math.max(5, Math.round((argb >>> 24) * factor)) << 24 | argb & 0xFFFFFF;
	}
}
