package io.github.resister.potpvputils.mixin.optional;

import io.github.resister.potpvputils.LegacyPotions;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.renderer.LevelEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Legacy Potion Colors for thrown potions: the splash (level events 2002 / 2007) gets its colour from the server as the
// event's data. Swap a modern effect colour for the old one. Other events' data never equals an effect colour.
@Mixin(LevelEventHandler.class)
public abstract class LevelEventColorMixin {

	@ModifyVariable(method = "levelEvent", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
	private int potpvputils$legacySplashColor(int data) {
		if (PotPvPUtils.config == null || !PotPvPUtils.config.legacyPotionColors) return data;
		return LegacyPotions.remapParticleColor(data);
	}
}
