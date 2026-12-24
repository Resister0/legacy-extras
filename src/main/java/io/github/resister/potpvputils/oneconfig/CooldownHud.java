package io.github.resister.potpvputils.oneconfig;

import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.apollo.Apollo;
import io.github.resister.potpvputils.apollo.PolyPlus;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.polyfrost.oneconfig.api.hud.v1.Hud;
import org.polyfrost.oneconfig.api.hud.v1.HudManager;
import org.polyfrost.oneconfig.api.hud.v1.LegacyHud;

// Only with OneConfig (OneClient): the server cooldowns (Apollo) as an element of OneClient's HUD editor ("Cooldowns",
// dragged and scaled there), from the old OneClient edition with the same id, so a placed element stays where it was.
// While the HUD is edited it shows an example so there's something to drag. Without OneConfig, Apollo draws the same
// row itself (Apollo.renderHud).
public class CooldownHud extends LegacyHud {

	public CooldownHud() {
		super("potpvputils_cooldowns", "Cooldowns", Hud.Category.getINFO());
	}

	static void register() {
		HudManager.register(new CooldownHud(), "potpvputils");
	}

	private static boolean editing() {
		try {
			return HudManager.INSTANCE.isEditing();
		} catch (Throwable t) {
			return false;
		}
	}

	@Override
	public float getWidth() {
		return Math.max(1, editing() ? 2 : Apollo.cooldownCount()) * Apollo.COOLDOWN_W;
	}

	@Override
	public float getHeight() {
		return Apollo.COOLDOWN_H;
	}

	@Override
	public void render(GuiGraphicsExtractor graphics) {
		if (Apollo.cooldownCount() > 0) Apollo.drawCooldownRow(graphics, 0, 0);
		else if (editing()) Apollo.drawExampleCooldowns(graphics, 0, 0);
	}

	@Override
	public boolean shouldShow() {
		if (PotPvPUtils.config != null && !PotPvPUtils.config.apolloCooldowns || PolyPlus.showsCooldowns()) return false;
		return Apollo.cooldownCount() > 0 || editing();
	}

	@Override
	public boolean update() {
		return false;
	}

	@Override
	public boolean showByDefault() {
		return true;
	}

	@Override
	public boolean hasBackground() {
		return false;
	}
}
