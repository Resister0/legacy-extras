package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.BlockHitSprint;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Block-hit sprint reset: after vanilla decided the sprint for this tick, and before LocalPlayer.tick sends it
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void potpvputils$blockHitSprint(CallbackInfo ci) {
		BlockHitSprint.afterAiStep((LocalPlayer) (Object) this);
	}
}
