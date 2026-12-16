package io.github.resister.potpvputils.mixin.optional;

import io.github.resister.potpvputils.LegacyPotions;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Legacy Potion Colors: an effect's colour from before 1.19.4 (LegacyPotions). The colour (RGB) keeps vanilla's alpha bits.
@Mixin(MobEffect.class)
public abstract class MobEffectColorMixin {

	@Unique
	private int potpvputils$legacyColor = -2; // -2 = not looked up yet

	@Inject(method = "getColor", at = @At("RETURN"), cancellable = true, require = 0)
	private void potpvputils$legacyColor(CallbackInfoReturnable<Integer> cir) {
		if (this.potpvputils$legacyColor == -2) this.potpvputils$legacyColor = LegacyPotions.legacyColor((MobEffect) (Object) this);
		if (this.potpvputils$legacyColor < 0) return;
		int original = cir.getReturnValueI();
		// Remembered even with the switch off, so particle colours can be mapped later (ParticleColorMixin)
		LegacyPotions.remember(original, this.potpvputils$legacyColor);
		if (PotPvPUtils.config == null || !PotPvPUtils.config.legacyPotionColors) return;
		cir.setReturnValue((original & 0xFF000000) | this.potpvputils$legacyColor);
	}
}
