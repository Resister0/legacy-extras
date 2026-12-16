package io.github.resister.potpvputils.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

// Mod Menu: the Configure button on Nexus Classic opens our settings screen. Only loaded when Mod Menu is installed.
public class ModMenuIntegration implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return PotPvPConfigScreen::new;
	}
}
