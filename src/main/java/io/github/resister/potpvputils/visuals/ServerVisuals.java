package io.github.resister.potpvputils.visuals;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.resister.potpvputils.LegacyHits;
import io.github.resister.potpvputils.LegacyUse;
import io.github.resister.potpvputils.PotPvPUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Server suggestions: a server sends a small JSON on the nexusclassic:visuals channel (format in Suggestion), the
// player is asked once per server (Apply / Not now / Never), and Apply is remembered and used on every later join. The
// player's own values are written down first (ServerMemory "active") and put back when leaving, also after a crash. Nothing
// is ever changed without the player's yes, and nothing is ever sent back to the server (it can't tell what was chosen).
// The same message carries the combat flags (LegacyUse: block-hit sprint reset, Q while eating).
public final class ServerVisuals {

	public static final Identifier CHANNEL = Identifier.fromNamespaceAndPath("nexusclassic", "visuals");
	// #1432: listened to only while 1.8 Movement Catch-up is on. The server never sends anything on it; the listening alone
	// (Fabric announces it when joining) tells the server this client follows the catch-up rule, so the server knows how this client
	// draws other players. The setting is read once when the game starts (the
	// announcement can't be taken back while connected), so changing it takes effect after a restart of the game.
	public static final Identifier CATCH_UP_CHANNEL = Identifier.fromNamespaceAndPath("nexusclassic", "catchup");

	// The mods whose settings a server may suggest. Another mod later = one more VisualTarget here.
	public static final List<VisualTarget> TARGETS = List.of(new NexusClassicTarget(), new OverflowAnimationsTarget());

	// Raw bytes; never throws while decoding (that would disconnect the player): too big is kept as a flag
	private record VisualsPayload(byte[] data, boolean tooBig) implements CustomPacketPayload {
		static final Type<VisualsPayload> TYPE = new Type<>(CHANNEL);
		static final StreamCodec<RegistryFriendlyByteBuf, VisualsPayload> CODEC = StreamCodec.of(
			(buf, payload) -> buf.writeBytes(payload.data()),
			buf -> {
				int n = buf.readableBytes();
				if (n > Suggestion.MAX_BYTES) {
					buf.skipBytes(n);
					return new VisualsPayload(new byte[0], true);
				}
				byte[] d = new byte[n];
				buf.readBytes(d);
				return new VisualsPayload(d, false);
			});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// The catch-up channel's payload: never sent by servers, read and dropped if one does
	private record CatchUpPayload() implements CustomPacketPayload {
		static final Type<CatchUpPayload> TYPE = new Type<>(CATCH_UP_CHANNEL);
		static final StreamCodec<RegistryFriendlyByteBuf, CatchUpPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
			},
			buf -> {
				buf.skipBytes(buf.readableBytes());
				return new CatchUpPayload();
			});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// A suggestion waiting to be shown (when no other screen is open)
	record Pending(String key, String handled, Suggestion suggestion, ServerMemory.Plan plan, String name) {
	}

	private static ServerMemory memory;
	// The catch-up channel was announced (the setting as it was when the game started): the server may then rely on it
	private static boolean catchUpListening;
	private static Pending pending;
	private static int pendingTicks;
	private static String lastHandled;
	private static final Set<String> NOT_NOW = new HashSet<>();
	private static boolean recovered;
	private static int recoverTicks;
	private static boolean warnedThisConnection;

	private ServerVisuals() {
	}

	public static void register() {
		memory = ServerMemory.load(FabricLoader.getInstance().getConfigDir().resolve("potpvputils-servers.json"));
		if (PotPvPUtils.config == null || !(PotPvPUtils.config.serverSuggestions || PotPvPUtils.config.blockHitSprintReset
			|| PotPvPUtils.config.legacyEatDrop || PotPvPUtils.config.legacySprintCrits || PotPvPUtils.config.legacyCatchUp)) return;
		try {
			PayloadTypeRegistry.clientboundPlay().register(VisualsPayload.TYPE, VisualsPayload.CODEC);
			ClientPlayNetworking.registerGlobalReceiver(VisualsPayload.TYPE, (payload, context) -> context.client().execute(() -> receive(payload)));
			if (PotPvPUtils.config.legacyCatchUp) {
				catchUpListening = true;
				PayloadTypeRegistry.clientboundPlay().register(CatchUpPayload.TYPE, CatchUpPayload.CODEC);
				ClientPlayNetworking.registerGlobalReceiver(CatchUpPayload.TYPE, (payload, context) -> {
					// nothing is expected here; the registration is the message
				});
			}
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't listen on {} ({}); server suggestions are off", CHANNEL, t.toString());
			return;
		}
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			leave();
			NOT_NOW.clear();
		}));
		// Proxy server switch with a loading screen: back to the configuration phase. The next server sends its own message.
		ClientConfigurationConnectionEvents.START.register((handler, client) -> client.execute(ServerVisuals::leave));
	}

	public static boolean catchUpListening() {
		return catchUpListening;
	}

	public static ServerMemory memory() {
		return memory;
	}

	// Left the server or moved on: the player's own values come back, the block-hit flag waits for the next server
	public static void leave() {
		LegacyUse.reset();
		LegacyHits.reset();
		pending = null;
		lastHandled = null;
		warnedThisConnection = false;
		restoreActive();
	}

	private static void receive(VisualsPayload payload) {
		if (payload.tooBig()) {
			warnOnce("a suggestion bigger than " + Suggestion.MAX_BYTES + " bytes was ignored");
			return;
		}
		Suggestion s;
		try {
			s = Suggestion.parse(payload.data(), ServerVisuals::spec);
		} catch (Suggestion.Invalid e) {
			warnOnce("a suggestion was ignored: " + e.getMessage());
			return;
		}
		LegacyUse.setServerFlags(s.blockingEndsSprint(), s.legacyEatDrop());
		LegacyHits.setServerFlags(s.sprintCrits(), s.lerpCatchUp());
		if (PotPvPUtils.config == null || !PotPvPUtils.config.serverSuggestions || memory == null) return;
		String address = address();
		if (address == null) return; // single player / LAN
		String key = ServerMemory.key(address, s.scope());
		String handled = key + "|" + s.fingerprint();
		if (handled.equals(lastHandled)) return; // the same message again (servers resend on combat profile changes)
		lastHandled = handled;
		if (!s.skipped().isEmpty()) PotPvPUtils.LOGGER.info("Nexus Classic: {} suggested settings that were skipped (not allowed, or the mod isn't installed): {}", key, s.skipped());
		// Another server, or a new list from this one: first give back whatever the last one changed
		restoreActive();
		pending = null;
		if (s.isEmpty()) return;
		Map<String, Object> current = current(s.settings().keySet());
		ServerMemory.Plan plan = ServerMemory.plan(s, memory.get(key), current, NOT_NOW.contains(handled));
		String name = s.name() != null ? s.name() : address;
		switch (plan.action()) {
			case APPLY -> {
				int n = apply(key, name, plan.changes());
				if (n > 0) toast(Component.literal("Using " + name + "'s visual settings"),
					Component.literal(n + (n == 1 ? " setting" : " settings") + ", yours come back when you leave"));
			}
			case ASK -> {
				pending = new Pending(key, handled, s, plan, name);
				pendingTicks = 0;
			}
			default -> {
				// NOTHING: already as suggested / not now; NEVER: the player said never for this server
			}
		}
	}

	// Client tick: crash recovery once, and the prompt when the player isn't in another screen
	public static void tick(Minecraft mc) {
		if (!recovered && mc.isGameLoadFinished() && mc.gui.overlay() == null) {
			// After a crash or a killed game the server's values may still be in place: give the player theirs back.
			// Waits a little for other mods' settings to load (up to 10 s), then restores what it can.
			ServerMemory.Active a = memory == null ? null : memory.active();
			if (a == null || mc.level == null && (allAvailable(a) || ++recoverTicks > 200)) {
				recovered = true;
				if (a != null) {
					PotPvPUtils.LOGGER.info("Nexus Classic: putting back your own settings from before {} (the game closed while they were changed)", a.key());
					restoreActive();
				}
			}
		}
		Pending p = pending;
		if (p == null || mc.player == null || mc.level == null) return;
		if (mc.gui.screen() != null || mc.gui.overlay() != null) return;
		if (++pendingTicks < 40) return; // 2 s in the world first
		pending = null;
		mc.gui.setScreen(new SuggestionScreen(p));
	}

	// ---------- the player's answer (SuggestionScreen) ----------

	static void answerApply(Pending p) {
		memory.remember(p.key(), p.name(), ServerMemory.Decision.APPLY, p.suggestion().settings(), LocalDate.now().toString());
		Map<String, Object> current = current(p.suggestion().settings().keySet());
		Map<String, Object> changes = new LinkedHashMap<>();
		p.suggestion().settings().forEach((id, v) -> {
			if (!ServerMemory.same(current.get(id), v)) changes.put(id, v);
		});
		apply(p.key(), p.name(), changes); // saves the memory too
	}

	static void answerNotNow(Pending p) {
		NOT_NOW.add(p.handled());
	}

	static void answerNever(Pending p) {
		memory.remember(p.key(), p.name(), ServerMemory.Decision.NEVER, Map.of(), LocalDate.now().toString());
		saveMemory();
	}

	// Settings page: forget a server (and give back its settings if they're in use right now)
	public static void forget(String key) {
		if (memory == null) return;
		ServerMemory.Active a = memory.active();
		if (a != null && a.key().equals(key)) restoreActive();
		memory.forget(key);
		lastHandled = null;
		saveMemory();
	}

	// ---------- applying and restoring ----------

	private static int apply(String key, String name, Map<String, Object> changes) {
		Map<String, Object> previous = new LinkedHashMap<>();
		Map<String, Object> applied = new LinkedHashMap<>();
		for (Map.Entry<String, Object> e : changes.entrySet()) {
			Target t = target(e.getKey());
			if (t == null) continue;
			Object before = t.target().get(t.option());
			if (before == null) continue;
			if (t.target().set(t.option(), e.getValue())) {
				previous.put(e.getKey(), before);
				applied.put(e.getKey(), e.getValue());
			}
		}
		memory.setActive(applied.isEmpty() ? null : new ServerMemory.Active(key, name, previous, applied));
		saveMemory(); // the player's own values are on disk before anything else can happen
		return applied.size();
	}

	private static void restoreActive() {
		if (memory == null) return;
		ServerMemory.Active a = memory.active();
		if (a == null) return;
		Map<String, Object> current = current(a.previous().keySet());
		Map<String, Object> back = ServerMemory.restore(a, current);
		Set<VisualTarget> touched = new HashSet<>();
		for (Map.Entry<String, Object> e : back.entrySet()) {
			Target t = target(e.getKey());
			if (t != null && t.target().set(t.option(), e.getValue())) touched.add(t.target());
		}
		for (VisualTarget t : touched) t.save();
		memory.setActive(null);
		saveMemory();
	}

	private static boolean allAvailable(ServerMemory.Active a) {
		for (String id : a.previous().keySet()) {
			VisualTarget t = byNamespace(id.substring(0, Math.max(0, id.indexOf(':'))));
			if (t != null && !t.available()) return false;
		}
		return true;
	}

	// ---------- helpers ----------

	record Target(VisualTarget target, String option) {
	}

	static Target target(String id) {
		int colon = id.indexOf(':');
		if (colon <= 0) return null;
		VisualTarget t = byNamespace(id.substring(0, colon));
		if (t == null || !t.available()) return null;
		String option = id.substring(colon + 1);
		return t.options().containsKey(option) ? new Target(t, option) : null;
	}

	private static VisualTarget byNamespace(String namespace) {
		for (VisualTarget t : TARGETS) if (t.namespace().equals(namespace)) return t;
		return null;
	}

	// The whitelist check for Suggestion.parse: only options of installed, reachable mods that are on their list
	private static OptionSpec spec(String id) {
		Target t = target(id);
		return t == null ? null : t.target().options().get(t.option());
	}

	private static Map<String, Object> current(Set<String> ids) {
		Map<String, Object> out = new LinkedHashMap<>();
		for (String id : ids) {
			Target t = target(id);
			Object v = t == null ? null : t.target().get(t.option());
			if (v != null) out.put(id, v);
		}
		return out;
	}

	// "OverflowAnimations: [1.20] Old Tooltip Style" and "On" -> "Off", for the prompt and the settings page
	static String describe(String id, Object value, boolean withCurrent) {
		Target t = target(id);
		if (t == null) return id + ": " + value;
		String line = t.target().displayName() + ": " + t.target().label(t.option()) + ": ";
		Object now = withCurrent ? t.target().get(t.option()) : null;
		return line + (now != null ? t.target().valueLabel(t.option(), now) + " → " : "") + t.target().valueLabel(t.option(), value);
	}

	private static String address() {
		ServerData server = Minecraft.getInstance().getCurrentServer();
		return server == null || server.ip == null || server.ip.isBlank() ? null : server.ip;
	}

	private static void saveMemory() {
		try {
			memory.save();
		} catch (Exception e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't save the server list ({})", e.toString());
		}
	}

	private static void warnOnce(String what) {
		if (warnedThisConnection) return;
		warnedThisConnection = true;
		PotPvPUtils.LOGGER.info("Nexus Classic: {}", what);
	}

	private static void toast(Component title, Component text) {
		Minecraft mc = Minecraft.getInstance();
		SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, title, text);
	}
}
