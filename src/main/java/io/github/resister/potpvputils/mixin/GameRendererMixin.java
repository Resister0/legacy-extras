package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.HurtCam;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// Hurt camera: vanilla tilts the screen by 14 degrees (times the Damage Tilt accessibility setting) when you get hit.
// Use the slider value instead. Modern versions write it as a double (14.0), older ones as a float (14.0F),
// so both are covered. require = 0 so the game still starts if another hurt cam mod (e.g. ShakeTweaks) already
// changed this; HurtCam logs a warning if neither ran.
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

	@ModifyConstant(method = "bobHurt", constant = @Constant(doubleValue = 14.0), require = 0)
	private double potpvputils$hurtCamDouble(double vanilla) {
		HurtCam.markHookWorks();
		return HurtCam.intensity();
	}

	@ModifyConstant(method = "bobHurt", constant = @Constant(floatValue = 14.0F), require = 0)
	private float potpvputils$hurtCamFloat(float vanilla) {
		HurtCam.markHookWorks();
		return HurtCam.intensity();
	}
}
