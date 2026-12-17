package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.LegacyHits;
import io.github.resister.potpvputils.LegacyUse;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Q while eating (#1337): look at the hand before the drop takes the item. HEAD only (OverflowAnimations wraps the
// swing call inside dropItem; a HEAD inject doesn't touch it).
// Sprint crit particles (#1432): look at the sprint before the attack (vanilla's attack ends it), show them after.
// Neither changes what is sent: the attack packet goes out first, unchanged.
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

	@Inject(method = "dropItem", at = @At("HEAD"))
	private void potpvputils$eatDrop(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
		LegacyUse.onDrop(player, fullStack);
	}

	@Inject(method = "attack", at = @At("HEAD"))
	private void potpvputils$sprintCritBefore(Player player, Entity target, CallbackInfo ci) {
		LegacyHits.beforeAttack(player, target);
	}

	@Inject(method = "attack", at = @At("TAIL"))
	private void potpvputils$sprintCritAfter(Player player, Entity target, CallbackInfo ci) {
		LegacyHits.afterAttack(player);
	}
}
