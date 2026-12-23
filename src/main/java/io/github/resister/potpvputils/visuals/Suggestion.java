package io.github.resister.potpvputils.visuals;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

// A server's suggestion, read from the nexusclassic:visuals payload and checked. The payload is UTF-8 JSON, nothing
// before it:
//   {"v": 1, "name": "Nexus Lifesteal", "scope": "lifesteal", "note": "Our pack has its own tooltips.",
//    "settings": {"overflowanimations:tooltipStyleRendering": false, "nexusclassic:legacyPotionColors": true}}
// v (required, 1 or higher: unknown fields of a newer version are ignored), settings (required, may be empty = "nothing
// suggested here", which undoes an earlier server's settings), name / scope / note optional. Every setting must be on the
// whitelist with an allowed value; anything else is skipped.
// Optional "combat": {"blockingEndsSprint": true, "legacyEatDrop": true} = the player's current combat profile counts a
// sword block as the end of a sprint, and has the 1.7 "Q while eating" rules (#1337). Also (#1432) "sprintCrits": true =
// the server counts critical hits while sprinting, like 1.7/1.8 (the mod then shows their particles at once, as a 1.8
// client did), and "lerpCatchUp": 1-16 = the server draws other players' movement already smoothed (one step per tick) and
// knows about the mod's 1.8 Movement Catch-up (only the 26.3 builds have it: read here so the message stays the same, not
// used). 0 or missing = off. Only used on Nexus Players' own addresses (NexusAddress); a server resends the whole message when
// that changes. A missing flag = off.
// No Minecraft classes, so it's unit-tested on its own.
public record Suggestion(String name, String scope, String note, Map<String, Object> settings, List<String> skipped,
	Boolean blockingEndsSprint, Boolean legacyEatDrop, Boolean sprintCrits, int lerpCatchUp) {

	public static final int MAX_CATCH_UP = 16;

	public static final int MAX_BYTES = 8192;
	public static final int MAX_SETTINGS = 48;
	public static final int MAX_NAME = 48;
	public static final int MAX_NOTE = 200;
	private static final Pattern SCOPE = Pattern.compile("[a-z0-9_.-]{0,32}");
	private static final Pattern ID = Pattern.compile("[a-z0-9_.-]{1,64}:[A-Za-z0-9_.-]{1,64}");

	public static final class Invalid extends Exception {
		public Invalid(String message) {
			super(message);
		}
	}

	// whitelist: full option id -> its spec, or null when it isn't allowed (or its mod isn't installed)
	public static Suggestion parse(byte[] data, Function<String, OptionSpec> whitelist) throws Invalid {
		if (data == null || data.length == 0) throw new Invalid("empty payload");
		if (data.length > MAX_BYTES) throw new Invalid("payload too big (" + data.length + " bytes, at most " + MAX_BYTES + ")");
		String text;
		try {
			text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data)).toString();
		} catch (CharacterCodingException e) {
			throw new Invalid("not UTF-8");
		}
		JsonObject json;
		try {
			JsonElement root = JsonParser.parseString(text);
			if (!root.isJsonObject()) throw new Invalid("not a JSON object");
			json = root.getAsJsonObject();
		} catch (RuntimeException e) {
			throw new Invalid("not JSON");
		}
		JsonElement v = json.get("v");
		if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber() || v.getAsDouble() < 1) {
			throw new Invalid("no version (\"v\": 1)");
		}
		JsonElement s = json.get("settings");
		if (s == null || !s.isJsonObject()) throw new Invalid("no \"settings\" object");
		JsonObject settings = s.getAsJsonObject();
		if (settings.size() > MAX_SETTINGS) throw new Invalid("too many settings (" + settings.size() + ", at most " + MAX_SETTINGS + ")");

		String scope = string(json, "scope", 32);
		if (scope == null) scope = "";
		scope = scope.toLowerCase(java.util.Locale.ROOT);
		if (!SCOPE.matcher(scope).matches()) throw new Invalid("bad scope (a-z, 0-9, _ . - only, at most 32)");

		Map<String, Object> accepted = new LinkedHashMap<>();
		List<String> skipped = new ArrayList<>();
		for (Map.Entry<String, JsonElement> e : settings.entrySet()) {
			String id = e.getKey();
			OptionSpec spec = ID.matcher(id).matches() ? whitelist.apply(id) : null;
			Object value = spec == null ? null : spec.accept(e.getValue());
			if (value == null) {
				skipped.add(clean(id, 80));
			} else {
				accepted.put(id, value);
			}
		}
		Boolean blockingEndsSprint = null, legacyEatDrop = null, sprintCrits = null;
		int lerpCatchUp = 0;
		JsonElement combat = json.get("combat");
		if (combat != null && combat.isJsonObject()) {
			blockingEndsSprint = flag(combat.getAsJsonObject(), "blockingEndsSprint");
			legacyEatDrop = flag(combat.getAsJsonObject(), "legacyEatDrop");
			sprintCrits = flag(combat.getAsJsonObject(), "sprintCrits");
			lerpCatchUp = ticks(combat.getAsJsonObject(), "lerpCatchUp");
		}
		return new Suggestion(nullIfBlank(clean(string(json, "name", 200), MAX_NAME)), scope,
			nullIfBlank(clean(string(json, "note", 1000), MAX_NOTE)), Collections.unmodifiableMap(accepted), List.copyOf(skipped),
			blockingEndsSprint, legacyEatDrop, sprintCrits, lerpCatchUp);
	}

	// A whole number of ticks 1..MAX_CATCH_UP in the "combat" object; anything else (missing, 0, a fraction, text, too big) = 0 = off
	private static int ticks(JsonObject combat, String key) {
		JsonElement e = combat.get(key);
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return 0;
		double d = e.getAsDouble();
		return d == Math.rint(d) && d >= 1 && d <= MAX_CATCH_UP ? (int) d : 0;
	}

	// A true/false flag in the "combat" object; anything else (missing, a string...) = null
	private static Boolean flag(JsonObject combat, String key) {
		JsonElement b = combat.get(key);
		return b != null && b.isJsonPrimitive() && b.getAsJsonPrimitive().isBoolean() ? b.getAsBoolean() : null;
	}

	// Nothing to apply here (an empty list, or nothing that passed the checks)
	public boolean isEmpty() {
		return settings.isEmpty();
	}

	// Same settings and values = same fingerprint, whatever the order they came in
	public String fingerprint() {
		return fingerprint(settings);
	}

	public static String fingerprint(Map<String, Object> settings) {
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, Object> e : new TreeMap<>(settings).entrySet()) {
			sb.append(e.getKey()).append('=').append(e.getValue()).append('\n');
		}
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder();
			for (int i = 0; i < 8; i++) hex.append(String.format("%02x", hash[i]));
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			return Integer.toHexString(sb.toString().hashCode());
		}
	}

	private static String string(JsonObject json, String key, int max) throws Invalid {
		JsonElement e = json.get(key);
		if (e == null || e.isJsonNull()) return null;
		if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new Invalid("\"" + key + "\" isn't text");
		String s = e.getAsString();
		return s.length() > max ? s.substring(0, max) : s;
	}

	// Plain text only: no colour codes (section sign), no control characters, no line breaks; cut to max
	static String clean(String s, int max) {
		if (s == null) return null;
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§') {
				i++; // skip the code letter too
				continue;
			}
			if (Character.isISOControl(c) || Character.getType(c) == Character.FORMAT) {
				if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') sb.append(' ');
				continue;
			}
			sb.append(c);
		}
		String out = sb.toString().trim().replaceAll(" {2,}", " ");
		return out.length() > max ? out.substring(0, max).trim() : out;
	}

	private static String nullIfBlank(String s) {
		return s == null || s.isBlank() ? null : s;
	}
}
