package io.github.resister.potpvputils.mixin.optional;

import io.github.resister.potpvputils.LegacyPotions;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.SpellParticleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Legacy Potion Colors for particles: the server sends effect particles (swirls around players: ColorParticleOption,
// entity_effect; effect / instant_effect: SpellParticleOption) with modern colours. Swap a modern effect colour for the
// old one when the particle options are made. Only exact effect colours change, so other coloured particles stay.
@Mixin({ColorParticleOption.class, SpellParticleOption.class})
public abstract class ParticleColorMixin {

	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, require = 0)
	private static int potpvputils$legacyParticleColor(int color) {
		if (PotPvPUtils.config == null || !PotPvPUtils.config.legacyPotionColors) return color;
		return LegacyPotions.remapParticleColor(color);
	}
}
