package io.github.resister.potpvputils;

import io.github.resister.potpvputils.mixin.optional.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;

// Clear Inventory (26.3 port of the 1.8.9 feature). Inventory backgrounds are big blits of a texture in
// textures/gui/container/ (the whole panel, or a chest's top and bottom halves). ClearInventoryBlitMixin skips those
// (150+ pixels wide, so small pieces like the furnace arrow, brewing bubbles and enchanting buttons still draw; most of
// those are sprites anyway) and draws thin dark lines around the skipped piece and around every slot inside it instead,
// so items don't just float. Works with any texture pack. Not in creative (its tabs and pages work differently).
public final class ClearInventory {

	public static final int MIN_PANEL_WIDTH = 150;
	public static final int LINE = 0xC0000000;

	private ClearInventory() {
	}

	// True = skip this blit (the lines are already drawn)
	public static boolean skip(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
		if (PotPvPUtils.config == null || !PotPvPUtils.config.clearInventory) return false;
		if (width < MIN_PANEL_WIDTH || texture == null) return false;
		String path = texture.getPath();
		if (!path.startsWith("textures/gui/container/") || path.contains("creative")) return false;
		Screen screen = Minecraft.getInstance().gui.screen();
		if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof CreativeModeInventoryScreen) return false;

		outline(graphics, x, y, x + width, y + height);
		try {
			ContainerScreenAccessor pos = (ContainerScreenAccessor) container;
			int left = pos.potpvputils$getLeftPos(), top = pos.potpvputils$getTopPos();
			for (Slot slot : container.getMenu().slots) {
				if (!slot.isActive()) continue;
				int sx = left + slot.x - 1, sy = top + slot.y - 1;
				// Only the slots inside this piece (a chest is drawn in two pieces)
				if (sx < x || sy < y || sx + 18 > x + width || sy + 18 > y + height) continue;
				outline(graphics, sx, sy, sx + 18, sy + 18);
			}
		} catch (Throwable ignored) {
			// Accessor didn't apply: only the outer lines
		}
		return true;
	}

	private static void outline(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
		g.fill(x1, y1, x2, y1 + 1, LINE);
		g.fill(x1, y2 - 1, x2, y2, LINE);
		g.fill(x1, y1 + 1, x1 + 1, y2 - 1, LINE);
		g.fill(x2 - 1, y1 + 1, x2, y2 - 1, LINE);
	}
}
