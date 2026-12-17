package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.LegacyUse;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Using items on a 1.7 ladder (LegacyUse): the Q-while-eating free tick and release, and a sprint ended, before this
// tick's movement; no sprint start while the 1.7 rule says no sprint (#1418: stopping it only at the TAIL let the tick
// move at sprint speed without a START_SPRINTING, a move the server can't explain); the TAIL check stays as a fallback.
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

	@Inject(method = "aiStep", at = @At("HEAD"))
	private void potpvputils$eatDrop(CallbackInfo ci) {
		LegacyUse.beforeAiStep((LocalPlayer) (Object) this);
	}

	@Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
	private void potpvputils$noSprintStart(CallbackInfoReturnable<Boolean> cir) {
		if (LegacyUse.noSprint((LocalPlayer) (Object) this)) cir.setReturnValue(false);
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void potpvputils$noSprintWhileUsing(CallbackInfo ci) {
		LegacyUse.afterAiStep((LocalPlayer) (Object) this);
	}
}
