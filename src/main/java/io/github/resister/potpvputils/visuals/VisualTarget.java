package io.github.resister.potpvputils.visuals;

import java.util.Map;

// A mod whose settings a server may suggest. Option ids are "<namespace>:<option>". To add another mod later: one class
// like OverflowAnimationsTarget (its own whitelist, reached by reflection with a fail-safe) and one line in
// ServerVisuals.TARGETS. Values are Boolean, String (a choice) or Integer.
public interface VisualTarget {

	// The prefix of this mod's option ids, e.g. "overflowanimations"
	String namespace();

	// The mod's name as players know it, e.g. "OverflowAnimations"
	String displayName();

	// Installed and reachable right now (false = its options are skipped, quietly)
	boolean available();

	// The whitelisted options that exist in the installed version, by option name (without the namespace)
	Map<String, OptionSpec> options();

	// The current value, or null if it can't be read
	Object get(String option);

	// Sets a value for now (not saved to the mod's file); false if it didn't take
	boolean set(String option, Object value);

	// Saves the mod's settings file (after the player's own values were put back)
	void save();

	// The option's name in the player's words, e.g. "[1.20] Old Tooltip Style"
	String label(String option);

	// A value in the player's words, e.g. "On", "1.7"
	String valueLabel(String option, Object value);
}
