package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.ServerDrag;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Drag to Reorder Servers: a saved server row's own click and per-frame drawing (26.4: the mouse position comes from the graphics object).
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class OnlineServerEntryMixin {

	@Inject(method = "mouseClicked", at = @At("HEAD"), require = 0)
	private void potpvputils$press(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		ServerDrag.onPress((ServerSelectionList.OnlineServerEntry) (Object) this, event);
	}

	@Inject(method = "extractContent", at = @At("RETURN"), require = 0)
	private void potpvputils$frame(GuiGraphicsExtractor graphics, boolean hovered, CallbackInfo ci) {
		ServerDrag.onRowFrame((ServerSelectionList.OnlineServerEntry) (Object) this, graphics, graphics.mouseX(), graphics.mouseY());
	}
}
