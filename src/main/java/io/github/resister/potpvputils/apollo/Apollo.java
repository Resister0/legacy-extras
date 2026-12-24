package io.github.resister.potpvputils.apollo;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.github.resister.potpvputils.PotPvPUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

// Lunar "Apollo" server features without Lunar Client: the server sends protobuf messages on the lunar:apollo channel
// (each one a google.protobuf.Any: 1 = type_url, 2 = value). Read straight off the network (CustomPayloadTapMixin, the
// same way OverflowAnimations reads its Apollo combat messages), so it works whether or not another mod also listens.
// Shown: waypoints (marker + name + distance), notifications (toast), cooldowns (icon + time left: renderHud here, or
// OneConfig's HUD editor element with OneConfig), team markers (Teams), glow, coloured fire and nametags (PlayerLooks).
// The channel is also registered (so the server starts sending) unless another mod already did. What PolyPlus shows itself
// is left to it (PolyPlus).
public final class Apollo {

	private static final Identifier CHANNEL = Identifier.fromNamespaceAndPath("lunar", "apollo");
	private static final String PREFIX = "type.googleapis.com/lunarclient.apollo.";

	private record Waypoint(String world, int x, int y, int z, int color, boolean preventRemoval, boolean hidden) {
	}

	private record Cooldown(long endMillis, long totalMillis, ItemStack icon) {
	}

	private static final Map<String, Waypoint> WAYPOINTS = new LinkedHashMap<>();
	private static final Map<String, Cooldown> COOLDOWNS = new LinkedHashMap<>();
	private static String world;
	private static boolean hideRemovable;

	// Only for registering the channel; the data itself is read by tap()
	private record ApolloPayload(byte[] data) implements CustomPacketPayload {
		static final Type<ApolloPayload> TYPE = new Type<>(CHANNEL);
		static final StreamCodec<RegistryFriendlyByteBuf, ApolloPayload> CODEC = StreamCodec.of(
			(buf, payload) -> buf.writeBytes(payload.data()),
			buf -> {
				byte[] d = new byte[buf.readableBytes()];
				buf.readBytes(d);
				return new ApolloPayload(d);
			});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private Apollo() {
	}

	// The server only sends Apollo messages when a mod listens on its channel. What arrives is read by tap(), so whose
	// listener it is doesn't matter; ours does nothing.
	private static volatile boolean othersChannel, listening;

	private static void claim() {
		try {
			PayloadTypeRegistry.clientboundPlay().register(ApolloPayload.TYPE, ApolloPayload.CODEC);
			listen();
		} catch (Throwable t) {
			othersChannel = true;
			PotPvPUtils.LOGGER.info("Apollo: another mod has lunar:apollo ({}), reading along", t.getMessage());
		}
	}

	// On every join: PolyPlus doesn't listen while its Lunar support is off. Does nothing when someone already listens.
	private static void listen() {
		if (listening) return;
		try {
			listening = ClientPlayNetworking.registerGlobalReceiver(new CustomPacketPayload.Type<CustomPacketPayload>(ApolloPayload.TYPE.id()), (payload, context) -> {
				// handled by tap()
			});
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Apollo: can't listen on lunar:apollo ({})", t.toString());
		}
	}

	// Free again before the next join, so PolyPlus can take it when it was switched on in the meantime
	private static void unlisten() {
		if (!othersChannel || !listening) return;
		ClientPlayNetworking.unregisterGlobalReceiver(ApolloPayload.TYPE.id());
		listening = false;
	}

	public static void register() {
		// Off by default (on by default with OneConfig), since real Lunar Client already shows all of this. Only tell the
		// server we speak Apollo when one of them is on (needs a restart), so nothing changes on Lunar Client.
		if (PotPvPUtils.config == null
			|| !(PotPvPUtils.config.apolloWaypoints || PotPvPUtils.config.apolloNotifications || PotPvPUtils.config.apolloCooldowns
				|| PotPvPUtils.config.apolloTeams || PotPvPUtils.config.apolloGlow || PotPvPUtils.config.apolloFire || PotPvPUtils.config.apolloNametags)) return;
		// Only once every mod has started: PolyPlus gives up on all its server features when the channel is taken before it
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(client -> claim());
		net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents.START.register((handler, client) -> listen());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> unlisten());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(Apollo::clear));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Apollo::clear));
		// Proxy server switch (/server, lobby -> game server): the client goes back to the configuration phase
		net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents.START.register((handler, client) -> client.execute(Apollo::clear));
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> drawBoxes());
		LevelRenderEvents.COLLECT_SUBMITS.register(Apollo::drawLabels);
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> Teams.draw(context.levelState().cameraRenderState, context.poseStack(), context.submitNodeCollector(), world));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("potpvputils", "apollo"), graphics -> renderHud(graphics));
	}

	public static void clear() {
		WAYPOINTS.clear();
		COOLDOWNS.clear();
		Teams.reset();
		PlayerLooks.reset();
		world = null;
	}

	// Waypoint key: hide / show the waypoints the server lets you remove
	public static void toggleHidden() {
		hideRemovable = !hideRemovable;
	}

	// Called with every custom payload packet's buffer (netty thread), before it's decoded. Reads a copy only.
	public static void tap(FriendlyByteBuf buf) {
		try {
			FriendlyByteBuf d = new FriendlyByteBuf(buf.duplicate());
			if (!CHANNEL.equals(d.readIdentifier())) return;
			byte[] data = new byte[d.readableBytes()];
			d.readBytes(data);
			Minecraft.getInstance().execute(() -> handle(data));
		} catch (Throwable ignored) {
			// Not ours or not readable
		}
	}

	private static void handle(byte[] data) {
		try {
			Proto any = new Proto(data);
			String type = null;
			Proto value = null;
			while (any.more()) {
				int t = any.tag();
				if (t >>> 3 == 1) type = any.string();
				else if (t >>> 3 == 2) value = any.message();
				else any.skip(t & 7);
			}
			if (type == null || !type.startsWith(PREFIX)) return;
			String name = type.substring(PREFIX.length());
			if (value == null) {
				// A message whose fields are all empty arrives without a value. That's normal for the resets and for a team
				// with nobody in it; for anything else there is nothing to show.
				if (!name.contains(".Reset") && !name.equals("team.v1.UpdateTeamMembersMessage")) return;
				value = new Proto(new byte[0]);
			}
			if (PlayerLooks.handle(name, value)) return;
			switch (name) {
				case "player.v1.UpdatePlayerWorldMessage" -> {
					world = firstString(value);
				}
				case "waypoint.v1.DisplayWaypointMessage" -> displayWaypoint(value);
				case "waypoint.v1.RemoveWaypointMessage" -> WAYPOINTS.remove(firstString(value));
				// Only the server's own are kept here. Sent when you arrive from another server without a loading screen.
				case "waypoint.v1.ResetWaypointsMessage" -> WAYPOINTS.clear();
				case "notification.v1.DisplayNotificationMessage" -> notification(value);
				case "cooldown.v1.DisplayCooldownMessage" -> cooldown(value);
				case "cooldown.v1.RemoveCooldownMessage" -> COOLDOWNS.remove(firstString(value));
				case "cooldown.v1.ResetCooldownsMessage" -> COOLDOWNS.clear();
				case "team.v1.UpdateTeamMembersMessage" -> Teams.handle(value);
				case "team.v1.ResetTeamMembersMessage" -> Teams.reset();
				default -> {
					// Not shown (yet)
				}
			}
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Apollo: couldn't read a message ({})", t.toString());
		}
	}

	private static String firstString(Proto m) {
		while (m.more()) {
			int t = m.tag();
			if (t >>> 3 == 1 && (t & 7) == 2) return m.string();
			m.skip(t & 7);
		}
		return "";
	}

	private static void displayWaypoint(Proto m) {
		String name = "";
		String w = null;
		int x = 0, y = 0, z = 0, color = 0xFFFFFFFF;
		boolean prevent = false, hidden = false;
		while (m.more()) {
			int t = m.tag();
			switch (t >>> 3) {
				case 1 -> name = m.string();
				case 2 -> {
					Proto loc = m.message();
					while (loc.more()) {
						int lt = loc.tag();
						switch (lt >>> 3) {
							case 1 -> w = loc.string();
							case 2 -> x = loc.sint32();
							case 3 -> y = loc.sint32();
							case 4 -> z = loc.sint32();
							default -> loc.skip(lt & 7);
						}
					}
				}
				case 3 -> {
					Proto c = m.message();
					while (c.more()) {
						int ct = c.tag();
						if (ct >>> 3 == 1) color = (int) c.varint();
						else c.skip(ct & 7);
					}
				}
				case 4 -> prevent = m.varint() != 0;
				case 5 -> hidden = m.varint() != 0;
				default -> m.skip(t & 7);
			}
		}
		if ((color >>> 24) == 0) color |= 0xFF000000;
		WAYPOINTS.put(name, new Waypoint(w, x, y, z, color, prevent, hidden));
	}

	private static void notification(Proto m) {
		if (PotPvPUtils.config != null && !PotPvPUtils.config.apolloNotifications || PolyPlus.showsNotifications()) return;
		String title = "", description = "";
		while (m.more()) {
			int t = m.tag();
			switch (t >>> 3) {
				case 1 -> title = m.string();
				case 2 -> description = m.string();
				default -> m.skip(t & 7);
			}
		}
		Minecraft mc = Minecraft.getInstance();
		SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
			Component.literal(title), Component.literal(description));
	}

	private static void cooldown(Proto m) {
		String name = "";
		long millis = 0;
		String item = null;
		while (m.more()) {
			int t = m.tag();
			switch (t >>> 3) {
				case 1 -> name = m.string();
				case 2 -> millis = Proto.durationMillis(m.message());
				case 3 -> {
					Proto icon = m.message();
					while (icon.more()) {
						int it = icon.tag();
						if (it >>> 3 == 1 && (it & 7) == 2) {
							Proto stack = icon.message();
							while (stack.more()) {
								int st = stack.tag();
								if (st >>> 3 == 2 && (st & 7) == 2) item = stack.string();
								else stack.skip(st & 7);
							}
						} else {
							icon.skip(it & 7);
						}
					}
				}
				default -> m.skip(t & 7);
			}
		}
		Item i = Items.AIR;
		if (item != null) {
			Identifier id = Identifier.tryParse(item.toLowerCase(Locale.ROOT));
			if (id != null) i = BuiltInRegistries.ITEM.getValue(id);
		}
		if (i == null || i == Items.AIR) i = Items.CLOCK;
		COOLDOWNS.put(name, new Cooldown(System.currentTimeMillis() + millis, Math.max(1, millis), new ItemStack(i)));
	}

	// ---------- HUD ----------

	// Cooldowns without OneConfig (Lunar Client shows its own; plain Fabric has nothing else): a row of item icons with
	// the time left, centred on the spot the two Cooldowns position sliders give. With OneConfig, CooldownHud in the
	// oneconfig package draws the same row where the player put it in the HUD editor instead.
	private static void renderHud(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || PotPvPUtils.config == null || PotPvPUtils.oneConfigHud || !PotPvPUtils.config.apolloCooldowns || PolyPlus.showsCooldowns()) return;
		int count = cooldownCount();
		if (count == 0) return;
		int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		int rowW = count * COOLDOWN_W;
		int x = Math.round(w * PotPvPUtils.config.cooldownsX / 100.0F) - rowW / 2;
		int y = Math.round(h * PotPvPUtils.config.cooldownsY / 100.0F) - COOLDOWN_H / 2;
		x = Math.max(0, Math.min(w - rowW, x));
		y = Math.max(0, Math.min(h - COOLDOWN_H, y));
		drawCooldownRow(graphics, x, y);
	}

	// Labels are drawn in the world (like nametags, through walls), with this frame's exact camera, so they stay
	// glued to the spot instead of being a picture re-placed on the HUD every frame (that's what made them twitch).
	private static void drawLabels(LevelSubmitContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || PotPvPUtils.config == null || !PotPvPUtils.config.apolloWaypoints || PolyPlus.showsWaypoints() || WAYPOINTS.isEmpty()) return;
		CameraRenderState camera = context.levelState().cameraRenderState;
		if (camera == null || !camera.initialized || camera.pos == null || camera.orientation == null) return;
		Vec3 cam = camera.pos;
		// World size of one GUI pixel at 1 block away, from the real projection (includes FOV changes like sprinting)
		float m11 = camera.projectionMatrix != null ? camera.projectionMatrix.m11() : 1.0F;
		float pixelAt1 = 2.0F / (m11 * Math.max(1, mc.getWindow().getGuiScaledHeight()));
		PoseStack pose = context.poseStack();
		SubmitNodeCollector out = context.submitNodeCollector();
		Font font = mc.font;
		for (Map.Entry<String, Waypoint> e : WAYPOINTS.entrySet()) {
			Waypoint wp = e.getValue();
			if (!visible(wp)) continue;
			// Label floats half a block above the box (the box is the block below the sent position)
			double dx = wp.x() + 0.5 - cam.x, dy = wp.y() + 0.5 - cam.y, dz = wp.z() + 0.5 - cam.z;
			double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
			int dist = (int) Math.round(distance);
			// Like Lunar: fades out as you get close (full from ~12 blocks, faint at ~5 and nearer)
			float alpha = (float) Math.max(0.2, Math.min(1.0, (distance - 4.0) / 8.0));
			// Same size on screen at any distance, a bit smaller far away (full up to ~30 blocks, half from ~300)
			float scale = (float) Math.max(0.5, Math.min(1.0, 1.6 - Math.log10(dist + 1.0) * 0.45));
			float unit = (float) (pixelAt1 * Math.max(distance, 0.5) * scale);
			// Draw far away labels beyond 64 blocks at 64 in the same direction (same look, avoids far-plane issues)
			double k = distance > 64 ? 64 / distance : 1;
			unit *= (float) k;
			String label = e.getKey() + " [" + dist + "m]";
			int tw = font.width(label);
			float halfW = tw / 2.0F + 4, halfH = 7, b = 1.0F / scale; // border ~1 GUI pixel thick
			int c = withAlpha(wp.color(), alpha);
			pose.pushPose();
			pose.translate(dx * k, dy * k, dz * k);
			pose.mulPose(new Matrix4f().rotation(camera.orientation));
			pose.scale(unit, -unit, unit);
			// Background inside the border, never overlapping it: overlapping see-through quads in the same plane get
			// re-sorted every frame, which made the border edges flicker
			out.submitTextBackground(pose, -halfW + b, -halfH + b, halfW - b, halfH - b, withAlpha(0x80000000, alpha), Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
			out.submitTextBackground(pose, -halfW, -halfH, halfW, -halfH + b, c, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
			out.submitTextBackground(pose, -halfW, halfH - b, halfW, halfH, c, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
			out.submitTextBackground(pose, -halfW, -halfH + b, -halfW + b, halfH - b, c, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
			out.submitTextBackground(pose, halfW - b, -halfH + b, halfW, halfH - b, c, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
			// Text in a later layer than the box: see-through text and backgrounds are drawn in separate batches and the
			// background batch came last, covering the text. order(1) makes the text draw after everything in order 0.
			out.order(1).submitText(pose, -tw / 2.0F, -4, Component.literal(label).getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH,
				FULL_BRIGHT, withAlpha(0xFFFFFFFF, alpha), 0, 0); // (..., mode, light, colour, background, outline)
			pose.popPose();
		}
	}

	private static final int FULL_BRIGHT = 0xF000F0;

	private static int withAlpha(int argb, float factor) {
		int a = Math.max(5, Math.round((argb >>> 24) * factor));
		return a << 24 | (argb & 0xFFFFFF);
	}

	// Like Lunar: a see-through box in the waypoint's colour around the waypoint block (the block below the position the
	// server sends, which is where Lunar draws it). Drawn in the world with Minecraft's own gizmo lines (smooth, no
	// wobble), on top of blocks like Lunar's. Added on the render thread each frame (LevelRenderEvents.BEFORE_GIZMOS).
	private static void drawBoxes() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || PotPvPUtils.config == null || !PotPvPUtils.config.apolloWaypoints || PolyPlus.showsWaypoints() || WAYPOINTS.isEmpty()) return;
		try (Gizmos.TemporaryCollection collection = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
			for (Waypoint wp : WAYPOINTS.values()) {
				if (!visible(wp)) continue;
				int rgb = wp.color() & 0xFFFFFF;
				BlockPos block = new BlockPos(wp.x(), wp.y() - 1, wp.z());
				if (!mc.level.getBlockState(block).isAir()) {
					// Waypoint on a block (e.g. Spawn's pressure plate): see-through box around that block
					Gizmos.cuboid(block, GizmoStyle.strokeAndFill(0xFF000000 | rgb, 2.0F, 0x50000000 | rgb)).setAlwaysOnTop();
				} else {
					// Waypoint in the air (exits etc.): a ring on the ground below it, like Lunar
					int groundY = block.getY();
					for (int i = 1; i <= 6; i++) {
						if (!mc.level.getBlockState(block.below(i)).isAir()) {
							groundY = block.getY() - i + 1;
							break;
						}
					}
					Gizmos.circle(new Vec3(wp.x() + 0.5, groundY + 0.02, wp.z() + 0.5), 1.0F, GizmoStyle.stroke(0xFF000000 | rgb, 2.0F));
				}
			}
		} catch (Throwable t) {
			// Keep the game running if the gizmo system changes
		}
	}

	private static String nameOf(Waypoint wp) {
		for (Map.Entry<String, Waypoint> e : WAYPOINTS.entrySet()) if (e.getValue() == wp) return e.getKey().trim();
		return "";
	}

	private static boolean visible(Waypoint wp) {
		if (wp.hidden()) return false;
		if (PotPvPUtils.config != null && PotPvPUtils.config.apolloHideSpawn && "spawn".equalsIgnoreCase(nameOf(wp))) return false;
		if (hideRemovable && !wp.preventRemoval()) return false;
		return world == null || wp.world() == null || wp.world().isEmpty() || wp.world().equals(world);
	}

	public static final int COOLDOWN_W = 22;
	public static final int COOLDOWN_H = 28;

	// Cooldowns still running (also drops finished ones)
	public static int cooldownCount() {
		long now = System.currentTimeMillis();
		COOLDOWNS.values().removeIf(c -> c.endMillis() <= now);
		return COOLDOWNS.size();
	}

	// The cooldown row at (x, y): item icon + time left under it, one per cooldown (drawn by CooldownHud)
	public static void drawCooldownRow(GuiGraphicsExtractor graphics, int x, int y) {
		long now = System.currentTimeMillis();
		for (Cooldown c : COOLDOWNS.values()) {
			drawCooldown(graphics, x, y, c.icon(), c.endMillis() - now);
			x += COOLDOWN_W;
		}
	}

	// Shown while dragging the HUD around
	public static void drawExampleCooldowns(GuiGraphicsExtractor graphics, int x, int y) {
		drawCooldown(graphics, x, y, new ItemStack(Items.ENDER_PEARL), 12_300);
		drawCooldown(graphics, x + COOLDOWN_W, y, new ItemStack(Items.GOLDEN_APPLE), 4_000);
	}

	private static void drawCooldown(GuiGraphicsExtractor graphics, int x, int y, ItemStack icon, long left) {
		Minecraft mc = Minecraft.getInstance();
		graphics.item(icon, x + 3, y);
		String time = left >= 10_000 ? (left / 1000) + "s" : String.format(Locale.ROOT, "%.1fs", Math.max(0, left) / 1000.0);
		graphics.text(mc.font, time, x + 11 - mc.font.width(time) / 2, y + 18, 0xFFE0E0E0, true);
	}
}
