package io.github.resister.potpvputils.oneconfig;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Objects;

import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.PotPvPUtilsConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.polyfrost.oneconfig.api.config.v1.Property;
import org.polyfrost.oneconfig.api.config.v1.Tree;

// Only with OneConfig (OneClient, or a player who added OneConfig). Started by name from PotPvPUtils after
// FabricLoader said OneConfig is loaded, so none of the classes in this package is loaded without it.
// - The "Nexus Classic" page in the right shift menu (NexusClassicPage), kept in step with the one settings store
//   (PotPvPUtilsConfig, config/potpvputils.json): store -> page when OneConfig has built the page and after every save
//   of the store (our own screen, Mod Menu, a server suggestion, a Reset button); page -> store when the player changes
//   something there (saved on the next tick, so dragging a slider doesn't write the file every frame).
// - The Cooldowns element in OneClient's HUD editor (CooldownHud).
public final class OneConfigSupport {

	private static NexusClassicPage page;
	private static Tree tree;
	// Copying store -> page: the page's change callbacks don't write back
	private static boolean pushing;
	private static volatile boolean dirty;
	private static boolean checkedBuilt;

	private OneConfigSupport() {
	}

	public static void start() {
		page = new NexusClassicPage(); // OneConfig builds it when it initialises its configs (onInitialized -> bind)
		PotPvPUtilsConfig.onSaved = OneConfigSupport::pushToPage;
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (!checkedBuilt) {
				// OneConfig builds the pages it was given before it started; one given later waits for this
				checkedBuilt = true;
				try {
					if (page.getTree() == null) page.preload();
				} catch (Throwable t) {
					PotPvPUtils.LOGGER.warn("Nexus Classic: OneConfig couldn't build its page ({})", t.toString());
				}
			}
			if (dirty && PotPvPUtils.config != null) {
				dirty = false;
				PotPvPUtils.config.save();
			}
		});
		try {
			CooldownHud.register();
			PotPvPUtils.oneConfigHud = true;
		} catch (Throwable t) {
			// Another OneConfig version: the cooldowns are drawn by Nexus Classic itself (Apollo.renderHud) instead
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't add Cooldowns to OneConfig's HUD editor, drawing it ourselves ({})", t.toString());
		}
	}

	// The page was built (at start, and again when the player switches OneConfig profiles)
	static void bind(Tree built) {
		tree = built;
		pushToPage();
		for (Field f : PotPvPUtilsConfig.class.getFields()) {
			if (!shared(f)) continue;
			Property<?> p = built.getProp(f.getName());
			if (p == null) continue;
			String name = f.getName();
			Property.recast(p).addCallback(value -> {
				if (!pushing) fromPage(name, value);
				return false; // never cancel the change
			});
		}
	}

	// A setting on both: in the store, not one that only matters without OneConfig, and one this Minecraft version has
	static boolean shared(Field f) {
		return PotPvPUtilsConfig.isSetting(f) && !PotPvPUtilsConfig.withoutOneConfigOnly(f)
			&& !PotPvPUtilsConfig.notInThisVersion(f);
	}

	// Store -> page
	private static void pushToPage() {
		Tree t = tree;
		PotPvPUtilsConfig config = PotPvPUtils.config;
		if (t == null || config == null || pushing) return;
		pushing = true;
		try {
			boolean changed = false;
			for (Field f : PotPvPUtilsConfig.class.getFields()) {
				if (!shared(f)) continue;
				Property<?> p = t.getProp(f.getName());
				if (p == null) continue;
				Object value = f.get(config);
				if (Objects.equals(p.get(), value)) continue;
				p.setAsSilently(value);
				refreshMenu(p);
				changed = true;
			}
			// OneConfig's own copy follows (it's only a copy: never read back over the store)
			if (changed && page != null) page.save();
		} catch (Throwable e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't update the OneConfig page ({})", e.toString());
		} finally {
			pushing = false;
		}
	}

	// Page -> store
	private static void fromPage(String name, Object value) {
		PotPvPUtilsConfig config = PotPvPUtils.config;
		if (config == null || value == null) return;
		try {
			Field f = PotPvPUtilsConfig.class.getField(name);
			Object v = convert(f.getType(), value);
			if (v == null || Objects.equals(f.get(config), v)) return;
			f.set(config, v);
			dirty = true;
		} catch (ReflectiveOperationException | RuntimeException e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't take {} from the OneConfig page ({})", name, e.toString());
		}
	}

	static Object convert(Class<?> type, Object value) {
		if (type == boolean.class) return value instanceof Boolean ? value : null;
		if (type == int.class) return value instanceof Number n ? Integer.valueOf(Math.round(n.floatValue())) : null;
		if (type == float.class) return value instanceof Number n ? Float.valueOf(n.floatValue()) : null;
		if (type == String.class) return value instanceof String ? value : null;
		return null;
	}

	// Make an open right shift menu show a value changed from code (internal OneConfig call, as in the old OneClient
	// edition; only how the menu looks, so it's skipped if this OneConfig doesn't have it)
	private static Method bump;
	private static boolean bumpLooked;

	private static void refreshMenu(Property<?> p) {
		try {
			if (!bumpLooked) {
				bumpLooked = true;
				bump = Class.forName("org.polyfrost.oneconfig.internal.ui.components.settings.OptionsKt").getMethod("bumpResetEpoch", Property.class);
			}
			if (bump != null) bump.invoke(null, p);
		} catch (Throwable ignored) {
		}
	}
}
