package io.github.resister.potpvputils.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.resister.potpvputils.Freelook;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// Camera.alignWithEntity points the camera where the entity looks (entity.getViewYRot / getViewXRot), and only
// then moves it back for third person. Swapping those two values puts the camera at the freelook angles, so the
// third person distance, wall collision and the front view's 180 degree flip all work like vanilla.
// Nametags and other camera-facing things follow the camera's rotation by themselves in modern Minecraft.
// require = 0: if another mod already changed this, the game still starts (Freelook logs a warning instead).
@Mixin(Camera.class)
public abstract class CameraMixin {

	@Unique
	private static boolean freelook$applies(Entity entity) {
		return Freelook.isActive() && entity == Minecraft.getInstance().player;
	}

	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"), require = 0)
	private float freelook$yaw(Entity entity, float partialTicks, Operation<Float> original) {
		if (freelook$applies(entity)) {
			Freelook.markCameraHookWorks();
			return Freelook.getCameraYaw();
		}
		return original.call(entity, partialTicks);
	}

	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"), require = 0)
	private float freelook$pitch(Entity entity, float partialTicks, Operation<Float> original) {
		if (freelook$applies(entity)) {
			return Freelook.getCameraPitch();
		}
		return original.call(entity, partialTicks);
	}
}
