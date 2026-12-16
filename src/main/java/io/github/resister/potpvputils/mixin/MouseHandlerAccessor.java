package io.github.resister.potpvputils.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// The mouse button that is currently held (null when none). Minecraft uses it for mouseDragged in menus.
// (isLeftPressed only updates when no menu is open, so it can't be used in the server list.)
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

	@Accessor("activeButton")
	@Nullable MouseButtonInfo potpvputils$getActiveButton();
}
