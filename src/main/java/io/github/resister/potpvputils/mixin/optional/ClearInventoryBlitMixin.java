package io.github.resister.potpvputils.mixin.optional;

import io.github.resister.potpvputils.ClearInventory;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Clear Inventory: skip the big inventory background blits (see ClearInventory). The two plain (no colour) blit
// overloads that inventory screens use; exact descriptors + require 0, so a different signature only disables this.
@Mixin(GuiGraphicsExtractor.class)
public abstract class ClearInventoryBlitMixin {

	@Inject(method = "blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V",
		at = @At("HEAD"), cancellable = true, require = 0)
	private void potpvputils$clearInventory(GuiPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int width, int height, int textureWidth, int textureHeight, CallbackInfo ci) {
		if (ClearInventory.skip((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height)) ci.cancel();
	}

	@Inject(method = "blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIII)V",
		at = @At("HEAD"), cancellable = true, require = 0)
	private void potpvputils$clearInventoryRegion(GuiPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, CallbackInfo ci) {
		if (ClearInventory.skip((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height)) ci.cancel();
	}
}
