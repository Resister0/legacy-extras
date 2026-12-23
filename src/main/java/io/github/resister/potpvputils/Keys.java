package io.github.resister.potpvputils;

import java.lang.reflect.Method;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.resister.potpvputils.config.PotPvPConfigScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

// Normal Minecraft key binds on every client, OneClient too (Options > Controls > Key Binds, own "Nexus Classic"
// category; the old OneClient edition used OneConfig's binds, importOldKeys moves them over once): Freelook (Left Alt) and Open Nexus Classic Settings (unbound, for when Mod Menu isn't there).
// (No InputConstants.Type.KEYSYM in 26.x: the 3-argument KeyMapping constructor picks the keyboard type itself.)
// Registered through Fabric API's key mapping helper, looked up by name because it was renamed for 26.x
// (keymapping.v1.KeyMappingHelper, before that keybinding.v1.KeyBindingHelper).
public final class Keys {

	private static KeyMapping freelook;
	private static KeyMapping settings;
	private static KeyMapping hideWaypoints;
	private static boolean freelookWasDown;
	private static boolean oldKeysChecked;

	private Keys() {
	}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("potpvputils", "main"));
		freelook = registerKey(new KeyMapping("key.potpvputils.freelook", InputConstants.KEY_LALT, category));
		settings = registerKey(new KeyMapping("key.potpvputils.settings", InputConstants.UNKNOWN.getValue(), category));
		hideWaypoints = registerKey(new KeyMapping("key.potpvputils.hide_waypoints", InputConstants.UNKNOWN.getValue(), category));
	}

	private static KeyMapping registerKey(KeyMapping key) {
		String[][] helpers = {
			{"net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper", "registerKeyMapping"},
			{"net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper", "registerKeyBinding"}};
		for (String[] h : helpers) {
			try {
				Method m = Class.forName(h[0]).getMethod(h[1], KeyMapping.class);
				return (KeyMapping) m.invoke(null, key);
			} catch (ClassNotFoundException | NoSuchMethodException ignored) {
				// try the next name
			} catch (Throwable t) {
				PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't register key {} ({})", key.getName(), t.toString());
				return null;
			}
		}
		PotPvPUtils.LOGGER.warn("Nexus Classic: Fabric API key binding helper not found, key {} isn't available", key.getName());
		return null;
	}

	// Every client tick
	public static void tick(Minecraft mc) {
		if (!oldKeysChecked) {
			oldKeysChecked = true;
			importOldKeys(mc);
		}
		if (freelook != null) {
			boolean down = freelook.isDown();
			if (down != freelookWasDown) {
				freelookWasDown = down;
				Freelook.onKey(down);
			}
		}
		if (hideWaypoints != null) {
			while (hideWaypoints.consumeClick()) io.github.resister.potpvputils.apollo.Apollo.toggleHidden();
		}
		if (settings != null) {
			while (settings.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new PotPvPConfigScreen(null));
			}
		}
	}

	// The old OneClient edition had its own key binds (OneConfig's); a player coming from it keeps their keys. Only
	// once (the settings file remembers it), only onto keys still on their default, on the first tick (options loaded).
	private static void importOldKeys(Minecraft mc) {
		boolean changed = importKey(freelook, PotPvPUtilsConfig.oldFreelookKey);
		changed |= importKey(hideWaypoints, PotPvPUtilsConfig.oldHideWaypointsKey);
		PotPvPUtilsConfig.oldFreelookKey = null;
		PotPvPUtilsConfig.oldHideWaypointsKey = null;
		if (!changed) return;
		try {
			KeyMapping.resetMapping();
			mc.options.save();
			PotPvPUtils.LOGGER.info("Nexus Classic: took over the old OneClient edition's key binds");
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't save the old key binds ({})", t.toString());
		}
	}

	private static boolean importKey(KeyMapping key, String name) {
		if (key == null || name == null || !key.isDefault()) return false;
		try {
			InputConstants.Key k = InputConstants.getKey(name);
			if (k == null || k.equals(InputConstants.UNKNOWN) || k.equals(key.getDefaultKey())) return false;
			key.setKey(k);
			return true;
		} catch (RuntimeException e) {
			return false;
		}
	}
}
