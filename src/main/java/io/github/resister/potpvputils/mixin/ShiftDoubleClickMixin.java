package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Reliable Shift Double-click (reliableShiftDoubleClick, default on).
// Vanilla 26.3 AbstractContainerScreen: every shift press sets lastQuickMoved = copy of the item in the pressed slot (EMPTY
// when the slot is empty). mouseReleased only moves "all of that item" (a QUICK_MOVE per matching slot) when
// lastQuickMoved is not empty. On the second press of a shift double-click the first press has already moved the stack
// out of the slot (the client predicts the move), so the slot is empty, lastQuickMoved is overwritten with EMPTY, and the
// release does nothing. It only works when the slot still holds an item (partial move, a late server correction): "half the time".
// Fix: if a shift press of a double-click finds the same slot empty and wipes lastQuickMoved, put back what it was. The loop
// in mouseReleased then sends the same QUICK_MOVE clicks vanilla would send when it works. Nothing else is touched.
@Mixin(AbstractContainerScreen.class)
public abstract class ShiftDoubleClickMixin {

	@Shadow
	private ItemStack lastQuickMoved;

	@Shadow
	private boolean doubleclick;

	@Shadow
	private Slot lastClickSlot;

	@Unique
	private ItemStack potpvputils$before = ItemStack.EMPTY;

	@Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), require = 0)
	private void potpvputils$remember(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		potpvputils$before = lastQuickMoved;
	}

	@Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("RETURN"), require = 0)
	private void potpvputils$restore(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		ItemStack before = potpvputils$before;
		potpvputils$before = ItemStack.EMPTY;
		if (PotPvPUtils.config == null || !PotPvPUtils.config.reliableShiftDoubleClick) return;
		// Only for a slot of the storage itself (chest, shulker, hopper...), never in the player's own inventory or for a click on
		// the player's half: spam shift-clicking soups to refill clicks the same emptied slot twice, and "move all" then threw every
		// soup back and forth between hotbar and inventory (owner 2026-12-21: "it severely messed up refilling").
		Object self = this;
		if (self instanceof InventoryScreen || self instanceof CreativeModeInventoryScreen) return;
		Slot slot = lastClickSlot;
		if (slot == null || slot.container instanceof Inventory) return;
		if (doubleclick && event.hasShiftDown() && lastQuickMoved.isEmpty() && !before.isEmpty()) {
			lastQuickMoved = before;
		}
	}
}
