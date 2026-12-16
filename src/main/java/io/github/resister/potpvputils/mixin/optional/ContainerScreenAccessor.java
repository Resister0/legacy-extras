package io.github.resister.potpvputils.mixin.optional;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Clear Inventory: where the inventory sits on screen (slot positions are relative to this)
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {

	@Accessor("leftPos")
	int potpvputils$getLeftPos();

	@Accessor("topPos")
	int potpvputils$getTopPos();
}
