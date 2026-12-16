package io.github.resister.potpvputils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;

// Legacy Potion Colors: snapshot 23w04a (1.19.4) recoloured 14 effects. These are the colours from before that
// (1.8.9's own values for the old effects, plus Slow Falling and Luck), used for potion bottles, tipped arrows,
// splash/lingering potions and anything else the client colours from the effect itself.
// Effect particles around players and potion splashes: the server sends those with the modern colours, so
// remapParticleColor swaps a modern effect colour for the old one (ParticleColorMixin, optional).
// Potion glint: not here, OverflowAnimations has it (Items > Potion Enchantment Glint: 1.7 / 1.8).
public final class LegacyPotions {

	private static final Map<String, Integer> LEGACY = Map.ofEntries(
		Map.entry("speed", 0x7CAFC6),
		Map.entry("slowness", 0x5A6C81),
		Map.entry("strength", 0x932423),
		Map.entry("instant_damage", 0x430A09),
		Map.entry("jump_boost", 0x22FF4C),
		Map.entry("resistance", 0x99453A),
		Map.entry("fire_resistance", 0xE49A3A),
		Map.entry("water_breathing", 0x2E5299),
		Map.entry("invisibility", 0x7F8392),
		Map.entry("night_vision", 0x1F1FA1),
		Map.entry("poison", 0x4E9331),
		Map.entry("wither", 0x352A27),
		Map.entry("slow_falling", 0xFFEFD1),
		Map.entry("luck", 0x339900));

	// Modern RGB -> legacy RGB, filled by MobEffectColorMixin from vanilla's own getColor values
	private static final Map<Integer, Integer> MODERN_TO_LEGACY = new ConcurrentHashMap<>();
	private static volatile boolean filled;

	private LegacyPotions() {
	}

	public static void remember(int modern, int legacy) {
		MODERN_TO_LEGACY.put(modern & 0xFFFFFF, legacy & 0xFFFFFF);
	}

	// A particle colour (ARGB or RGB) from the server: a modern effect colour becomes the legacy one, alpha kept
	public static int remapParticleColor(int color) {
		if (!filled) {
			filled = true;
			try {
				for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) effect.getColor();
			} catch (Throwable ignored) {
			}
		}
		Integer legacy = MODERN_TO_LEGACY.get(color & 0xFFFFFF);
		return legacy == null ? color : (color & 0xFF000000) | legacy;
	}

	// -1 = keep the modern colour
	public static int legacyColor(MobEffect effect) {
		try {
			var key = BuiltInRegistries.MOB_EFFECT.getKey(effect);
			if (key == null || !"minecraft".equals(key.getNamespace())) return -1;
			return LEGACY.getOrDefault(key.getPath(), -1);
		} catch (Throwable t) {
			return -1;
		}
	}
}
