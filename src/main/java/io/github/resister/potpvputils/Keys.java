package io.github.resister.potpvputils;

import java.lang.reflect.Method;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.resister.potpvputils.config.PotPvPConfigScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

// Lunar Client edition: normal Minecraft key binds instead of OneConfig's (Options > Controls > Key Binds, own
// "Nexus Classic" category): Freelook (Left Alt) and Open Nexus Classic Settings (unbound, for when Mod Menu isn't there).
// (No InputConstants.Type.KEYSYM in 26.3: the 3-argument KeyMapping constructor picks the keyboard type itself.)
// Registered through Fabric API's key mapping helper, looked up by name because it was renamed for 26.x
// (keymapping.v1.KeyMappingHelper, before that keybinding.v1.KeyBindingHelper).
public final class Keys {

	private static KeyMapping freelook;
	private static KeyMapping settings;
	private static KeyMapping hideWaypoints;
	private static boolean freelookWasDown;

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
}
