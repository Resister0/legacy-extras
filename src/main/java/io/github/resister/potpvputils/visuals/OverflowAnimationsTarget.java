package io.github.resister.potpvputils.visuals;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import io.github.resister.potpvputils.PotPvPUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.locale.Language;

// OverflowAnimations ("Old Animations", Polyfrost; configured through OneConfig). Reached only by reflection at runtime:
// Nexus Classic doesn't need it to build or to run, and contains none of its code. What is read is its public config:
// OverflowAnimationsConfig.instance() has one public object per category (movement, items, screen, other, fixes) whose
// public fields are the settings; the OneConfig tree (Config.getTree()) holds a property for each, and a value is set
// through that property when it matches the field (so OneConfig's own callbacks run), else on the field. If anything is
// missing or different (the mod isn't installed, a newer version renamed things), its options are simply not offered and
// this is logged once.
// Its option names are the field names; the player sees the mod's own words from its language file
// ("overflowanimations.<field>", "overflowanimations.enum.<Type>.<VALUE>").
public final class OverflowAnimationsTarget implements VisualTarget {

	private static final String MOD_ID = "overflowanimations";
	private static final String CONFIG = "org.polyfrost.overflowanimations.config.OverflowAnimationsConfig";
	private static final String[] CATEGORIES = {"movement", "items", "screen", "other", "fixes"};

	// How things look, and nothing else: no fog, void, water or sky-visibility options, no camera, crosshair or
	// hurt-camera options, no item scale/position numbers, no debug screen, no "fixes", nothing that changes what you
	// can see of other players or the world, nothing that changes input. On/off and choice options only.
	static final List<String> WHITELIST = List.of(
		// items and hands
		"itemGlint", "armorGlint", "potionGlint", "glintOnItemDrops2D", "glintOnItemFramed2D", "droppedItems2D",
		"itemFramed2D", "firstPersonItemPositions", "thirdPersonItemPositions", "fishingRodVersion",
		"thinFishingRodLineThickness", "punchingDuringUsage", "punchingDuringUsageParticles", "legacySwingAnimation",
		"swapSwingAnimation", "equipAnimationVersion", "durabilityBarColors", "legacyItemRarities", "legacyProjectiles",
		"fireballModel", "potionColors", "coloredPotionBottles",
		// screens
		"tooltipStyleRendering", "slotHoverStyleRendering", "healthBarFlashing", "inventoryEffects", "tabListStyle",
		"legacyWidgetHoverTextColor", "listBackgroundGradient", "legacyLoadingScreen",
		// players and effects
		"hitColorArmor", "damageTintStyle", "damageTintHeldItems", "damageTintCape", "glintAffectsArmorTint",
		"sneakAnimation", "capeMovement", "deathLimbs", "bowArmMovement", "thirdPersonBlockAnimation", "heldItemArmLogic",
		"flameDimensions", "flameOffset",
		// sky
		"blueVoidSky", "oldCloudRendering");

	private record Slot(Object owner, Field field) {
	}

	private Object instance;
	private final Map<String, Slot> slots = new HashMap<>();
	private final Map<String, Object> properties = new HashMap<>();
	private Map<String, OptionSpec> options;
	private boolean failed;

	@Override
	public String namespace() {
		return MOD_ID;
	}

	@Override
	public String displayName() {
		return "OverflowAnimations";
	}

	@Override
	public boolean available() {
		if (failed || !FabricLoader.getInstance().isModLoaded(MOD_ID)) return false;
		connect();
		return instance != null && !slots.isEmpty();
	}

	private void connect() {
		if (instance != null || failed) return;
		try {
			Class<?> c = Class.forName(CONFIG);
			try {
				if (!(Boolean) c.getMethod("isLoaded").invoke(null)) return; // not loaded yet: try again later
			} catch (NoSuchMethodException ignored) {
				// older/newer version without it: go on
			}
			Object inst = c.getMethod("instance").invoke(null);
			if (inst == null) return;
			for (String category : CATEGORIES) {
				Object owner;
				try {
					owner = c.getField(category).get(inst);
				} catch (NoSuchFieldException e) {
					continue;
				}
				if (owner == null) continue;
				for (Field f : owner.getClass().getFields()) {
					if (!Modifier.isStatic(f.getModifiers()) && !Modifier.isFinal(f.getModifiers())) slots.putIfAbsent(f.getName(), new Slot(owner, f));
				}
			}
			instance = inst;
			indexTree(inst);
			List<String> missing = new ArrayList<>();
			for (String name : WHITELIST) if (!slots.containsKey(name)) missing.add(name);
			PotPvPUtils.LOGGER.info("Nexus Classic: server suggestions can reach OverflowAnimations ({} of {} listed options, {} through OneConfig){}",
				WHITELIST.size() - missing.size(), WHITELIST.size(), properties.size(), missing.isEmpty() ? "" : "; not in this version: " + missing);
		} catch (Throwable t) {
			failed = true;
			slots.clear();
			properties.clear();
			PotPvPUtils.LOGGER.info("Nexus Classic: OverflowAnimations' settings can't be reached ({}); servers can't suggest them", t.toString());
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void indexTree(Object inst) {
		try {
			Object tree = inst.getClass().getMethod("getTree").invoke(inst);
			if (tree == null) return;
			Method onAllProps = tree.getClass().getMethod("onAllProps", BiConsumer.class);
			BiConsumer<String, Object> visit = (path, prop) -> {
				try {
					Object id = prop.getClass().getMethod("getID").invoke(prop);
					String name = last(id != null ? id.toString() : path);
					Slot slot = slots.get(name);
					if (slot == null || properties.containsKey(name) || !WHITELIST.contains(name)) return;
					Object now = prop.getClass().getMethod("get").invoke(prop);
					if (now != null && now.equals(slot.field().get(slot.owner()))) properties.put(name, prop);
				} catch (Throwable ignored) {
					// this one is set on the field instead
				}
			};
			onAllProps.invoke(tree, (BiConsumer) visit);
		} catch (Throwable t) {
			properties.clear(); // fields only
		}
	}

	private static String last(String id) {
		int i = Math.max(id.lastIndexOf('.'), id.lastIndexOf('/'));
		return i >= 0 ? id.substring(i + 1) : id;
	}

	@Override
	public Map<String, OptionSpec> options() {
		if (options != null) return options;
		if (!available()) return Map.of();
		Map<String, OptionSpec> map = new LinkedHashMap<>();
		for (String name : WHITELIST) {
			Slot slot = slots.get(name);
			if (slot == null) continue;
			Class<?> type = slot.field().getType();
			String id = MOD_ID + ":" + name;
			if (type == boolean.class) map.put(name, OptionSpec.bool(id));
			else if (type.isEnum()) {
				List<String> names = new ArrayList<>();
				for (Object constant : type.getEnumConstants()) names.add(((Enum<?>) constant).name());
				map.put(name, OptionSpec.choice(id, names));
			}
		}
		return options = map;
	}

	@Override
	public Object get(String option) {
		Slot slot = options().containsKey(option) ? slots.get(option) : null;
		if (slot == null) return null;
		try {
			Object v = slot.field().get(slot.owner());
			return v instanceof Enum<?> e ? e.name() : v;
		} catch (Throwable t) {
			return null;
		}
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public boolean set(String option, Object value) {
		Slot slot = options().containsKey(option) ? slots.get(option) : null;
		if (slot == null) return false;
		try {
			Class<?> type = slot.field().getType();
			Object v;
			if (type == boolean.class && value instanceof Boolean) v = value;
			else if (type.isEnum() && value instanceof String s) v = Enum.valueOf((Class<Enum>) type, s);
			else return false;
			Object prop = properties.get(option);
			boolean viaProperty = false;
			if (prop != null) {
				try {
					Object ok = prop.getClass().getMethod("set", Object.class).invoke(prop, v);
					viaProperty = true;
					// OneConfig said no (a callback refused it): respect that, don't force the field
					if (Boolean.FALSE.equals(ok) && !v.equals(slot.field().get(slot.owner()))) return false;
				} catch (Throwable ignored) {
					// the property couldn't be used: the field below
				}
			}
			if (!viaProperty && !v.equals(slot.field().get(slot.owner()))) slot.field().set(slot.owner(), v);
			return v.equals(slot.field().get(slot.owner()));
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't set OverflowAnimations' {} ({})", option, t.toString());
			return false;
		}
	}

	@Override
	public void save() {
		if (instance == null) return;
		try {
			instance.getClass().getMethod("save").invoke(instance);
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't save OverflowAnimations' settings ({})", t.toString());
		}
	}

	@Override
	public String label(String option) {
		return Language.getInstance().getOrDefault(MOD_ID + "." + option, option);
	}

	@Override
	public String valueLabel(String option, Object value) {
		if (value instanceof Boolean b) return b ? "On" : "Off";
		Slot slot = slots.get(option);
		if (slot != null && slot.field().getType().isEnum()) {
			return Language.getInstance().getOrDefault(MOD_ID + ".enum." + slot.field().getType().getSimpleName() + "." + value, String.valueOf(value));
		}
		return String.valueOf(value);
	}
}
