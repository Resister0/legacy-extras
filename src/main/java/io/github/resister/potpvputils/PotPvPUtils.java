package io.github.resister.potpvputils;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PotPvPUtils implements ClientModInitializer {

	public static final Logger LOGGER = LoggerFactory.getLogger("NexusClassic");

	public static PotPvPUtilsConfig config;

	@Override
	public void onInitializeClient() {
		// Lunar Client edition: own config file + settings screen (Mod Menu or the settings key), normal key binds
		config = PotPvPUtilsConfig.load();
		Keys.register();
		io.github.resister.potpvputils.apollo.Apollo.register();
		io.github.resister.potpvputils.visuals.ServerVisuals.register(); // server suggestions + the block-hit sprint flag

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			Keys.tick(minecraft);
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
}
