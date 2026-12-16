package io.github.resister.potpvputils.visuals;

import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

// One setting a server may suggest: its full id ("<mod>:<option>"), what kind of value it takes and which values are
// allowed. Only options on a whitelist get a spec (see the VisualTarget classes): anything else a server sends is dropped.
// No Minecraft classes here, so it's unit-tested on its own.
public record OptionSpec(String id, Kind kind, List<String> choices, int min, int max) {

	public enum Kind {
		BOOLEAN, CHOICE, NUMBER
	}

	public static OptionSpec bool(String id) {
		return new OptionSpec(id, Kind.BOOLEAN, List.of(), 0, 0);
	}

	public static OptionSpec choice(String id, List<String> choices) {
		return new OptionSpec(id, Kind.CHOICE, List.copyOf(choices), 0, 0);
	}

	public static OptionSpec number(String id, int min, int max) {
		return new OptionSpec(id, Kind.NUMBER, List.of(), min, max);
	}

	// The value as Boolean / String / Integer if it is allowed for this option, else null
	public Object accept(JsonElement element) {
		if (element == null || !element.isJsonPrimitive()) return null;
		JsonPrimitive p = element.getAsJsonPrimitive();
		switch (kind) {
			case BOOLEAN -> {
				return p.isBoolean() ? p.getAsBoolean() : null;
			}
			case CHOICE -> {
				if (!p.isString()) return null;
				String s = p.getAsString();
				for (String c : choices) {
					if (c.equals(s)) return c;
				}
				return null;
			}
			case NUMBER -> {
				if (!p.isNumber()) return null;
				double d = p.getAsDouble();
				if (d != Math.rint(d) || d < min || d > max) return null;
				return (int) d;
			}
			default -> {
				return null;
			}
		}
	}

	// Same check for a value already in Java form (e.g. read back from the memory file)
	public Object accept(Object value) {
		if (value instanceof Boolean b) return accept(new JsonPrimitive(b));
		if (value instanceof Number n) return accept(new JsonPrimitive(n));
		if (value instanceof String s) return accept(new JsonPrimitive(s));
		return null;
	}
}
