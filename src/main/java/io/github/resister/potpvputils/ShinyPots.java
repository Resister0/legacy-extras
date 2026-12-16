package io.github.resister.potpvputils;

import java.io.InputStream;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// Shiny Pots (like the 1.7 ShinyPots mod / CheatBreaker): potions in the hotbar and inventories get the enchantment
// glint over their whole slot square, not just the bottle. Drawn by GuiGraphicsExtractorMixin right before the
// item itself, so it sits behind the potion (like CheatBreaker) and the count stays readable. Two scrolling glint layers at vanilla's angles (-50 and 10 degrees)
// and speeds (3 s and 4.873 s), clipped to the 16x16 square, added on top like 1.7. Strength = how bright.
public final class ShinyPots {

	private static final Identifier GLINT = Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");
	private static final int TEX = 128;
	private static Boolean glintExists;

	// The shine only ever adds light (like 1.7's additive glint), done with normal blending so it works everywhere: the
	// glint texture is turned into a copy whose alpha is each pixel's brightness and whose colour is the pixel's colour at
	// full brightness (dark parts become see-through). An earlier version used its own additive render pipeline; in the
	// HUD (hotbar) that pipeline's blending wasn't applied, so the dark glint texture was laid over the slot and darkened it.
	private static final Identifier SHINE = Identifier.fromNamespaceAndPath("potpvputils", "shiny_pots_glint");
	private static boolean shineReady;
	private static boolean shineFailed;

	// After a resource pack change: build the shine again from the new glint texture
	public static void reset() {
		shineReady = false;
		shineFailed = false;
		glintExists = null;
	}

	// 1.7 / CheatBreaker ADD the glint onto the slot, which turns it a pale lavender. Normal blending replaces part of the
	// slot with the glint colour instead, which looked too saturated; mixing the colour 45% toward white looks like 1.7.
	private static int soften(int channel) {
		return channel + (255 - channel) * 45 / 100;
	}

	private static boolean ensureShine() {
		if (shineReady) return true;
		if (shineFailed) return false;
		try {
			Minecraft mc = Minecraft.getInstance();
			var resource = mc.getResourceManager().getResource(GLINT);
			if (resource.isEmpty()) {
				shineFailed = true;
				return false;
			}
			NativeImage img;
			try (InputStream in = resource.get().open()) {
				img = NativeImage.read(in);
			}
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = 0; x < img.getWidth(); x++) {
					int c = img.getPixel(x, y);
					int a = c >>> 24, c1 = c >> 16 & 0xFF, c2 = c >> 8 & 0xFF, c3 = c & 0xFF;
					int lum = Math.max(c1, Math.max(c2, c3));
					if (lum == 0 || a == 0) {
						img.setPixel(x, y, 0);
						continue;
					}
					img.setPixel(x, y, (lum * a / 255) << 24 | soften(c1 * 255 / lum) << 16 | soften(c2 * 255 / lum) << 8 | soften(c3 * 255 / lum));
				}
			}
			mc.getTextureManager().register(SHINE, new DynamicTexture(() -> "Shiny Pots glint", img));
			shineReady = true;
		} catch (Throwable t) {
			shineFailed = true;
			PotPvPUtils.LOGGER.warn("Shiny Pots: couldn't build the shine texture, using a plain purple shine", t);
		}
		return shineReady;
	}

	private ShinyPots() {
	}

	public static boolean isPotion(ItemStack stack) {
		if (!(stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION))) return false;
		// Only potions with effects shine (water / awkward / mundane bottles don't), like the glint on 1.7
		return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).hasEffects();
	}

	// Last stack drawn by the main hook (item(...)), so the backup hook doesn't draw it twice
	private static ItemStack lastStack;
	private static int lastX;
	private static int lastY;
	private static boolean backupLogged;

	// Main hook: right before the item, so the shine sits behind it
	public static void drawBehind(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
		lastStack = stack;
		lastX = x;
		lastY = y;
		draw(graphics, stack, x, y);
	}

	// Backup hook (stack count): only when the main hook didn't run for this stack, e.g. a mod draws items its own way
	public static void drawBackup(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
		if (stack == lastStack && x == lastX && y == lastY) return;
		if (!backupLogged && stack != null && !stack.isEmpty()) {
			backupLogged = true;
			PotPvPUtils.LOGGER.info("Shiny Pots: items are drawn without GuiGraphicsExtractor.item, using the backup hook");
		}
		draw(graphics, stack, x, y);
	}

	public static void draw(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
		PotPvPUtilsConfig config = PotPvPUtils.config;
		if (config == null || !config.shinyPots || stack.isEmpty() || !isPotion(stack)) return;
		int alpha = Math.round(config.shinyPotsStrength * 2.55F);
		if (alpha <= 0) return;

		if (glintExists == null) {
			glintExists = ensureShine();
			if (!glintExists) PotPvPUtils.LOGGER.warn("Shiny Pots: no usable {}, using a plain purple shine", GLINT);
		}

		long now = Util.getMillis();
		// CheatBreaker's shine reaches a little past the item into the slot border
		int extra = Math.max(0, config.shinyPotsSize);
		graphics.enableScissor(x - extra, y - extra, x + 16 + extra, y + 16 + extra);
		if (glintExists) {
			int color = (alpha << 24) | 0xFFFFFF;
			layer(graphics, x, y, -50.0F, (now % 3000L) / 3000.0F, color);
			layer(graphics, x, y, 10.0F, (now % 4873L) / 4873.0F, color);
		} else {
			graphics.fill(x - extra, y - extra, x + 16 + extra, y + 16 + extra, (alpha / 2 << 24) | 0x8040CC);
		}
		graphics.disableScissor();
	}

	private static void layer(GuiGraphicsExtractor graphics, int x, int y, float degrees, float progress, int color) {
		var pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x + 8.0F, y + 8.0F);
		pose.rotate((float) Math.toRadians(degrees));
		// A 32x32 piece of the glint texture (covers the rotated 16x16 square), sliding along the texture over time.
		// The texture doesn't repeat by itself, so the piece is drawn in two parts where it wraps around.
		int u = (int) (progress * TEX);
		int first = Math.min(32, TEX - u);
		graphics.blit(RenderPipelines.GUI_TEXTURED, SHINE, -16, -16, u, 0.0F, first, 32, TEX, TEX, color);
		if (first < 32) graphics.blit(RenderPipelines.GUI_TEXTURED, SHINE, -16 + first, -16, 0.0F, 0.0F, 32 - first, 32, TEX, TEX, color);
		pose.popMatrix();
	}
}
