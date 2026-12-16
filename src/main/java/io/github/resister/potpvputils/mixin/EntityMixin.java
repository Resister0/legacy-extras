package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Mouse movement normally turns the player (MouseHandler.turnPlayer -> LocalPlayer.turn).
// While freelooking, turn the camera instead.
@Mixin(Entity.class)
public abstract class EntityMixin {

	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void freelook$turnCamera(double yRot, double xRot, CallbackInfo ci) {
		if (Freelook.isActive() && (Object) this == Minecraft.getInstance().player) {
			Freelook.turnCamera(yRot, xRot);
			ci.cancel();
		}
	}
}
