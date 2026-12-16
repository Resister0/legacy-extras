package io.github.resister.potpvputils;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

// Holds the freelook state. The mixins ask this class what to do.
public final class Freelook {

	private static boolean active;
	private static float cameraYaw;
	private static float cameraPitch;
	private static CameraType previousCameraType;

	// Set by CameraMixin when it really changes the camera; used to warn in the log if the hook is missing
	private static boolean cameraHookWorks;
	private static int activeTicks;
	private static boolean warned;

	private Freelook() {
	}

	private static PotPvPUtilsConfig config() {
		return PotPvPUtils.config;
	}

	public static boolean isActive() {
		return active;
	}

	public static float getCameraYaw() {
		return cameraYaw;
	}

	public static float getCameraPitch() {
		return cameraPitch;
	}

	public static void markCameraHookWorks() {
		cameraHookWorks = true;
	}

	// Called by Keys when the Freelook key goes down (true) or up (false)
	static void onKey(boolean down) {
		PotPvPUtilsConfig config = config();
		if (config == null || !config.freelookEnabled) return;
		if (config.isToggleMode()) {
			if (down) setActive(!active);
		} else {
			setActive(down);
		}
	}

	private static void setActive(boolean value) {
		Minecraft mc = Minecraft.getInstance();
		if (value == active) return;
		if (value) {
			// Can only freelook in a world, looking through your own eyes
			if (mc.level == null || mc.player == null || mc.getCameraEntity() != mc.player) return;
			cameraYaw = mc.player.getYRot();
			cameraPitch = mc.player.getXRot();
			previousCameraType = mc.options.getCameraType();
			mc.options.setCameraType(config().freelookCameraType());
			activeTicks = 0;
			active = true;
		} else {
			active = false;
			if (previousCameraType != null) mc.options.setCameraType(previousCameraType);
		}
	}

	// Called every game tick
	public static void tick() {
		if (!active) return;
		PotPvPUtilsConfig config = config();
		Minecraft mc = Minecraft.getInstance();
		boolean shouldStop = config == null || !config.freelookEnabled || mc.level == null || mc.player == null
			|| mc.getCameraEntity() != mc.player;
		// In hold mode, opening chat or a menu would swallow the key release, so stop freelook then
		if (!shouldStop && !config.isToggleMode() && mc.gui.screen() != null) shouldStop = true;
		if (shouldStop) {
			setActive(false);
			return;
		}
		if (!cameraHookWorks && !warned && ++activeTicks > 40) {
			warned = true;
			PotPvPUtils.LOGGER.warn("Freelook: the camera hook never ran (Camera.alignWithEntity changed in this Minecraft version?)");
		}
	}

	// Mouse movement while freelooking turns the camera instead of the player.
	// Same maths as vanilla's Entity.turn (the deltas already include your mouse sensitivity).
	public static void turnCamera(double yawDelta, double pitchDelta) {
		PotPvPUtilsConfig config = config();
		float scale = config.sensitivity / 100.0F;
		cameraYaw += (float) yawDelta * 0.15F * scale;
		if (!config.lockPitch) {
			float pitch = (float) pitchDelta * 0.15F * scale;
			cameraPitch += config.invertPitch ? -pitch : pitch;
			if (cameraPitch > 90.0F) cameraPitch = 90.0F;
			if (cameraPitch < -90.0F) cameraPitch = -90.0F;
		}
	}
}
