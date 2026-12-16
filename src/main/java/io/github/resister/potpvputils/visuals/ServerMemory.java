package io.github.resister.potpvputils.visuals;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

// What the player decided per server (config/potpvputils-servers.json), and the settings that are switched over right now
// ("active": the player's own values from before, so they come back when leaving, also after a crash). Also the plan:
// what to do with a suggestion that just came in. No Minecraft classes, so it's unit-tested on its own.
public final class ServerMemory {

	public enum Decision {
		APPLY, NEVER
	}

	// One remembered server: its name, what the player chose, and (for APPLY) exactly which settings they agreed to
	public record Entry(String key, String name, Decision decision, String fingerprint, Map<String, Object> settings, String date) {
	}

	// Settings switched over right now: the player's own values (previous) and the server's (applied)
	public record Active(String key, String name, Map<String, Object> previous, Map<String, Object> applied) {
	}

	public enum Action {
		NOTHING, APPLY, ASK, NEVER
	}

	// changes = only the settings that differ from what the player has now; changed = they accepted an older list before
	public record Plan(Action action, Map<String, Object> changes, boolean changed) {
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path file;
	private final Map<String, Entry> servers = new TreeMap<>();
	private Active active;

	private ServerMemory(Path file) {
		this.file = file;
	}

	// "Play.Example.net:25565" + "lifesteal" -> "play.example.net#lifesteal". The address is the one the player typed
	// (a network's lobby and games share it), the scope is the server's own name for the part of the network it is.
	public static String key(String address, String scope) {
		String a = address == null ? "" : address.trim().toLowerCase(Locale.ROOT);
		if (a.endsWith(":25565")) a = a.substring(0, a.length() - 6);
		while (a.endsWith(".")) a = a.substring(0, a.length() - 1);
		return scope == null || scope.isEmpty() ? a : a + "#" + scope;
	}

	public static ServerMemory load(Path file) {
		ServerMemory memory = new ServerMemory(file);
		if (file == null || !Files.exists(file)) return memory;
		try (Reader reader = Files.newBufferedReader(file)) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			JsonObject servers = json.has("servers") && json.get("servers").isJsonObject() ? json.getAsJsonObject("servers") : new JsonObject();
			for (Map.Entry<String, JsonElement> e : servers.entrySet()) {
				if (!e.getValue().isJsonObject()) continue;
				JsonObject o = e.getValue().getAsJsonObject();
				Decision d;
				try {
					d = Decision.valueOf(text(o, "decision").toUpperCase(Locale.ROOT));
				} catch (IllegalArgumentException ex) {
					continue;
				}
				memory.servers.put(e.getKey(), new Entry(e.getKey(), text(o, "name"), d, text(o, "fingerprint"), values(o, "settings"), text(o, "date")));
			}
			if (json.has("active") && json.get("active").isJsonObject()) {
				JsonObject a = json.getAsJsonObject("active");
				memory.active = new Active(text(a, "key"), text(a, "name"), values(a, "previous"), values(a, "applied"));
			}
		} catch (Exception e) {
			// unreadable file: start empty (the old one is overwritten at the next save)
		}
		return memory;
	}

	public synchronized void save() throws java.io.IOException {
		if (file == null) return;
		JsonObject json = new JsonObject();
		JsonObject servers = new JsonObject();
		for (Entry e : this.servers.values()) {
			JsonObject o = new JsonObject();
			o.addProperty("name", e.name());
			o.addProperty("decision", e.decision().name().toLowerCase(Locale.ROOT));
			if (e.fingerprint() != null) o.addProperty("fingerprint", e.fingerprint());
			if (!e.settings().isEmpty()) o.add("settings", toJson(e.settings()));
			if (e.date() != null) o.addProperty("date", e.date());
			servers.add(e.key(), o);
		}
		json.add("servers", servers);
		if (active != null) {
			JsonObject a = new JsonObject();
			a.addProperty("key", active.key());
			a.addProperty("name", active.name());
			a.add("previous", toJson(active.previous()));
			a.add("applied", toJson(active.applied()));
			json.add("active", a);
		}
		Files.createDirectories(file.getParent());
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try (Writer writer = Files.newBufferedWriter(tmp)) {
			GSON.toJson(json, writer);
		}
		Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}

	public synchronized Entry get(String key) {
		return servers.get(key);
	}

	public synchronized void remember(String key, String name, Decision decision, Map<String, Object> settings, String date) {
		Map<String, Object> kept = decision == Decision.APPLY ? new LinkedHashMap<>(settings) : Map.of();
		servers.put(key, new Entry(key, name, decision, decision == Decision.APPLY ? Suggestion.fingerprint(settings) : null, kept, date));
	}

	public synchronized boolean forget(String key) {
		return servers.remove(key) != null;
	}

	public synchronized List<Entry> entries() {
		return new ArrayList<>(servers.values());
	}

	public synchronized Active active() {
		return active;
	}

	public synchronized void setActive(Active active) {
		this.active = active;
	}

	// ---------- the plan ----------

	// What to do with a suggestion. current: the player's values now for each suggested id.
	public static Plan plan(Suggestion s, Entry remembered, Map<String, Object> current, boolean notNowThisSession) {
		Map<String, Object> changes = new LinkedHashMap<>();
		for (Map.Entry<String, Object> e : s.settings().entrySet()) {
			if (!same(current.get(e.getKey()), e.getValue())) changes.put(e.getKey(), e.getValue());
		}
		if (remembered != null && remembered.decision() == Decision.NEVER) return new Plan(Action.NEVER, changes, false);
		boolean accepted = remembered != null && remembered.decision() == Decision.APPLY;
		if (accepted && s.fingerprint().equals(remembered.fingerprint())) {
			return new Plan(changes.isEmpty() ? Action.NOTHING : Action.APPLY, changes, false);
		}
		if (changes.isEmpty() || notNowThisSession) return new Plan(Action.NOTHING, changes, false);
		return new Plan(Action.ASK, changes, accepted);
	}

	// What to set back when leaving: the player's own value, unless they changed that setting themselves meanwhile
	public static Map<String, Object> restore(Active active, Map<String, Object> current) {
		Map<String, Object> back = new LinkedHashMap<>();
		if (active == null) return back;
		for (Map.Entry<String, Object> e : active.previous().entrySet()) {
			String id = e.getKey();
			if (current.containsKey(id) && same(current.get(id), active.applied().get(id))) back.put(id, e.getValue());
		}
		return back;
	}

	public static boolean same(Object a, Object b) {
		if (a instanceof Number x && b instanceof Number y) return x.doubleValue() == y.doubleValue();
		return a != null && a.equals(b);
	}

	// ---------- JSON helpers ----------

	private static String text(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
	}

	private static Map<String, Object> values(JsonObject o, String key) {
		Map<String, Object> out = new LinkedHashMap<>();
		JsonElement e = o.get(key);
		if (e == null || !e.isJsonObject()) return out;
		for (Map.Entry<String, JsonElement> v : e.getAsJsonObject().entrySet()) {
			if (!v.getValue().isJsonPrimitive()) continue;
			JsonPrimitive p = v.getValue().getAsJsonPrimitive();
			if (p.isBoolean()) out.put(v.getKey(), p.getAsBoolean());
			else if (p.isNumber()) {
				double d = p.getAsDouble();
				out.put(v.getKey(), d == Math.rint(d) && Math.abs(d) < Integer.MAX_VALUE ? (Object) (int) d : (Object) d);
			} else out.put(v.getKey(), p.getAsString());
		}
		return out;
	}

	private static JsonObject toJson(Map<String, Object> values) {
		JsonObject o = new JsonObject();
		for (Map.Entry<String, Object> e : values.entrySet()) {
			Object v = e.getValue();
			if (v instanceof Boolean b) o.addProperty(e.getKey(), b);
			else if (v instanceof Number n) o.addProperty(e.getKey(), n);
			else if (v != null) o.addProperty(e.getKey(), v.toString());
		}
		return o;
	}
}
