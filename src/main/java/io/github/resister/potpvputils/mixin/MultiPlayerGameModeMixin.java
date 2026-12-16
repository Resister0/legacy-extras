package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.LegacyUse;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Q while eating (#1337): look at the hand before the drop takes the item. HEAD only (OverflowAnimations wraps the
// swing call inside dropItem; a HEAD inject doesn't touch it).
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

	@Inject(method = "dropItem", at = @At("HEAD"))
	private void potpvputils$eatDrop(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
		LegacyUse.onDrop(player, fullStack);
	}
}
