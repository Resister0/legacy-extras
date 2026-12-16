package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.LegacyUse;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Using items on a 1.7 ladder (LegacyUse): the Q-while-eating free tick and release before this tick's movement,
// and no sprint while using an item after vanilla decided the sprint (before LocalPlayer.tick sends it)
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

	@Inject(method = "aiStep", at = @At("HEAD"))
	private void potpvputils$eatDrop(CallbackInfo ci) {
		LegacyUse.beforeAiStep((LocalPlayer) (Object) this);
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void potpvputils$noSprintWhileUsing(CallbackInfo ci) {
		LegacyUse.afterAiStep((LocalPlayer) (Object) this);
	}
}
