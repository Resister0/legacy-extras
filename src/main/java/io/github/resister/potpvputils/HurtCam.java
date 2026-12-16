package io.github.resister.potpvputils;

import net.minecraft.client.Minecraft;

// Hurt Camera slider. GameRendererMixin swaps vanilla's 14 for the slider value.
public final class HurtCam {

	private static boolean hookWorks;
	private static int hurtTicksSeen;
	private static boolean warned;

	private HurtCam() {
	}

	public static float intensity() {
		return PotPvPUtils.config != null ? PotPvPUtils.config.hurtCamIntensity : PotPvPUtilsConfig.VANILLA_HURT_CAM;
	}

	public static void markHookWorks() {
		hookWorks = true;
	}

	// Writes one warning to the log if you got hurt a few times but the hook never ran
	public static void tick() {
		if (hookWorks || warned) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.hurtTime > 0 && ++hurtTicksSeen > 30) {
			warned = true;
			PotPvPUtils.LOGGER.warn("Hurt Camera: the hook never ran (GameRenderer.bobHurt changed in this Minecraft version?)");
		}
	}
}
