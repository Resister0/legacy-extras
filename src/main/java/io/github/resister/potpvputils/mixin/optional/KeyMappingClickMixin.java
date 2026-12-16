package io.github.resister.potpvputils.mixin.optional;

import io.github.resister.potpvputils.HitDelayClick;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Hit Delay Fix, click only: vanilla calls keyAttack.consumeClick() once per real click (press) and then startAttack.
// Remember that a click happened so the miss delay is only reset for real clicks. Optional: if this fails to apply,
// the Hit Delay Fix just does nothing (vanilla behaviour) instead of crashing.
@Mixin(KeyMapping.class)
public abstract class KeyMappingClickMixin {

	@Inject(method = "consumeClick", at = @At("RETURN"))
	private void potpvputils$attackClicked(CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.options != null && (Object) this == mc.options.keyAttack) {
			HitDelayClick.clicked = true;
		}
	}
}
