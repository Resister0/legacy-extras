package io.github.resister.potpvputils.visuals;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.PotPvPUtilsConfig;
import io.github.resister.potpvputils.config.Slider;
import io.github.resister.potpvputils.config.Switch;

// Nexus Classic's own settings a server may suggest ("nexusclassic:<field>"). Only how potions and inventories look:
// no Hit Delay Fix, Freelook, Clear Glass, String Colour or hurt camera (those change what you can see or do), no keys.
public final class NexusClassicTarget implements VisualTarget {

	// option -> spec (numbers: the slider's own range)
	static final List<String> WHITELIST = List.of("legacyPotionColors", "shinyPots", "shinyPotsStrength", "shinyPotsSize", "clearInventory");

	private Map<String, OptionSpec> options;

	@Override
	public String namespace() {
		return "nexusclassic";
	}

	@Override
	public String displayName() {
		return "Nexus Classic";
	}

	@Override
	public boolean available() {
		return PotPvPUtils.config != null;
	}

	@Override
	public Map<String, OptionSpec> options() {
		if (options != null) return options;
		Map<String, OptionSpec> map = new LinkedHashMap<>();
		for (String name : WHITELIST) {
			Field f = field(name);
			if (f == null) continue;
			String id = namespace() + ":" + name;
			if (f.getType() == boolean.class) map.put(name, OptionSpec.bool(id));
			else if (f.getType() == int.class && f.isAnnotationPresent(Slider.class)) {
				Slider s = f.getAnnotation(Slider.class);
				map.put(name, OptionSpec.number(id, (int) Math.ceil(s.min()), (int) Math.floor(s.max())));
			}
		}
		return options = map;
	}

	private static Field field(String name) {
		try {
			Field f = PotPvPUtilsConfig.class.getField(name);
			return PotPvPUtilsConfig.isSetting(f) ? f : null;
		} catch (NoSuchFieldException e) {
			return null;
		}
	}

	@Override
	public Object get(String option) {
		Field f = options().containsKey(option) ? field(option) : null;
		if (f == null || PotPvPUtils.config == null) return null;
		try {
			return f.get(PotPvPUtils.config);
		} catch (IllegalAccessException e) {
			return null;
		}
	}

	@Override
	public boolean set(String option, Object value) {
		Field f = options().containsKey(option) ? field(option) : null;
		if (f == null || PotPvPUtils.config == null) return false;
		try {
			if (f.getType() == boolean.class && value instanceof Boolean b) f.setBoolean(PotPvPUtils.config, b);
			else if (f.getType() == int.class && value instanceof Number n) f.setInt(PotPvPUtils.config, n.intValue());
			else return false;
			return true;
		} catch (IllegalAccessException e) {
			return false;
		}
	}

	@Override
	public void save() {
		if (PotPvPUtils.config != null) PotPvPUtils.config.save();
	}

	@Override
	public String label(String option) {
		Field f = field(option);
		if (f == null) return option;
		if (f.isAnnotationPresent(Switch.class)) return f.getAnnotation(Switch.class).title();
		if (f.isAnnotationPresent(Slider.class)) return f.getAnnotation(Slider.class).title();
		return option;
	}

	@Override
	public String valueLabel(String option, Object value) {
		if (value instanceof Boolean b) return b ? "On" : "Off";
		return String.valueOf(value);
	}
}
