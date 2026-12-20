package io.github.resister.potpvputils;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PotPvPUtils implements ClientModInitializer {

	public static final Logger LOGGER = LoggerFactory.getLogger("NexusClassic");

	public static PotPvPUtilsConfig config;

	// OneConfig is there (OneClient, or a player who added it) and our page + HUD element are registered
	public static boolean oneConfig;
	// The Cooldowns element is in OneConfig's HUD editor (then Apollo's own cooldown row stays off)
	public static boolean oneConfigHud;
	// /nexusclassic is registered (Lunar / plain Fabric only)
	private static boolean commands;

	@Override
	public void onInitializeClient() {
		// One jar for Lunar Client, plain Fabric (+ Mod Menu) and OneClient. Everywhere: our own settings file and
		// screen (Mod Menu or the settings key) and normal key binds. With OneConfig also its right shift page and the
		// Cooldowns element in its HUD editor (oneconfig package, only loaded when OneConfig is there).
		boolean hasOneConfig = isOneConfigLoaded();
		config = PotPvPUtilsConfig.load(hasOneConfig);
		Keys.register();
		if (hasOneConfig) oneConfig = startOneConfig();
		// /nexusclassic for Lunar and plain Fabric (OneClient has its right shift menu; nothing changes there)
		if (!oneConfig) {
			try {
				NexusCommands.register();
				commands = true;
			} catch (Throwable t) {
				LOGGER.warn("Nexus Classic: client commands aren't available ({})", t.toString());
			}
		}
		io.github.resister.potpvputils.apollo.Apollo.register();
		io.github.resister.potpvputils.visuals.ServerVisuals.register(); // server suggestions + the block-hit sprint flag

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			Keys.tick(minecraft);
			if (commands) NexusCommands.tick(minecraft);
			Freelook.tick();
			HurtCam.tick();
			io.github.resister.potpvputils.visuals.ServerVisuals.tick(minecraft);
			io.github.resister.potpvputils.respack.ClearGlass.tick();
			io.github.resister.potpvputils.respack.StringColour.tick();
		});

		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			ServerListButton.afterInit(minecraft, screen);
			ServerDrag.afterInit(minecraft, screen);
			OptionsLayout.afterInit(minecraft, screen);
		});
	}

	private static boolean isOneConfigLoaded() {
		FabricLoader loader = FabricLoader.getInstance();
		return loader.isModLoaded("oneconfigv1") || loader.isModLoaded("oneconfig");
	}

	// By name, so no OneConfig class is ever loaded without OneConfig. If anything in it fails (another OneConfig
	// version), the mod carries on as on Lunar: own screen, own Cooldowns HUD.
	private static boolean startOneConfig() {
		try {
			Class.forName("io.github.resister.potpvputils.oneconfig.OneConfigSupport").getMethod("start").invoke(null);
			LOGGER.info("Nexus Classic: OneConfig found, settings are on the right shift page too");
			return true;
		} catch (Throwable t) {
			Throwable cause = t instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : t;
			LOGGER.warn("Nexus Classic: OneConfig is there but its page couldn't be set up, using Nexus Classic's own screen ({})", cause.toString());
			return false;
		}
	}
}
