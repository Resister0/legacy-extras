package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Reliable Shift Double-click (reliableShiftDoubleClick, default on). Rewritten in 1.0.32 after watching a real 26.3 client;
// 26.4 has slot widgets instead of slots here, the clicks and the bug are the same (AbstractContainerScreen.updateLastQuickMoved).
//
// What vanilla does (seen in the game, every click logged): "move all of this item" lives in mouseReleased and runs only when
// lastQuickMoved (the item of the last shift-click) is not empty. With an EMPTY cursor the first shift press moves the stack
// away, and the second press of the double-click finds the slot empty and overwrites lastQuickMoved with EMPTY: the release
// does nothing, every time. With an item ON the cursor the press does not write that field (the release does), so it works
// every time. That is the whole "works half the time".
//
// The fix: for a shift double-click on a slot of a chest-type storage (chest, barrel, ender chest, shulker box) that the first
// press just emptied, keep what the first press moved for the length of that one click, so vanilla's own release loop runs
// exactly as it does with an item on the cursor: one QUICK_MOVE per matching slot of the storage, nothing else. The value is
// taken away again when the click ends, and it is only kept when
//   - the press before this one was the shift-click that emptied this very slot, and nothing else was shift-moved since
//     (26.4 also moves items with the keyboard),
//   - the slot belongs to the storage, not to the player's inventory, and the button is let go over a storage slot.
// Everything else (your own inventory, the player half of a chest, furnaces, hoppers, creative, single shift-clicks, plain
// double-click) is untouched: the game sends the same clicks as without the mod.
@Mixin(AbstractContainerScreen.class)
public abstract class ShiftDoubleClickMixin {

	@Shadow
	private ItemStack lastQuickMoved;

	@Shadow
	private boolean doubleclick;

	@Shadow
	private SlotWidget lastClickSlotWidget;

	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Shadow
	protected SlotWidget getHoveredSlot() {
		throw new AssertionError();
	}

	@Unique
	private ItemStack potpvputils$before = ItemStack.EMPTY;

	// the storage slot that the press before this one emptied with a shift-click (null: there was no such press)
	@Unique
	private Slot potpvputils$emptied;
	// what that press moved
	@Unique
	private ItemStack potpvputils$moved = ItemStack.EMPTY;

	// true from the press that kept lastQuickMoved until that click's release
	@Unique
	private boolean potpvputils$kept;

	@Unique
	private static Slot potpvputils$slot(SlotWidget widget) {
		return widget == null ? null : widget.slot();
	}

	@Unique
	private boolean potpvputils$storage(Slot slot) {
		return slot != null && !(slot.container instanceof Inventory) && (menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu);
	}

	@Unique
	private void potpvputils$drop() {
		if (potpvputils$kept) {
			potpvputils$kept = false;
			lastQuickMoved = ItemStack.EMPTY; // what vanilla had here
		}
	}

	@Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), require = 0)
	private void potpvputils$remember(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		potpvputils$drop(); // a release never came
		potpvputils$before = lastQuickMoved;
	}

	@Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("RETURN"), require = 0)
	private void potpvputils$keep(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		ItemStack before = potpvputils$before;
		Slot emptied = potpvputils$emptied;
		ItemStack moved = potpvputils$moved;
		potpvputils$before = ItemStack.EMPTY;
		potpvputils$emptied = null;
		potpvputils$moved = ItemStack.EMPTY;
		// Vanilla writes a new value on every shift press on a slot with an empty cursor, and on no other press.
		if (lastQuickMoved == before) return;
		if (PotPvPUtils.config == null || !PotPvPUtils.config.reliableShiftDoubleClick) return;
		Slot slot = potpvputils$slot(lastClickSlotWidget);
		if (!potpvputils$storage(slot)) return;
		if (!lastQuickMoved.isEmpty()) {
			if (!slot.hasItem()) { // the whole stack left: the next press will find the slot empty
				potpvputils$emptied = slot;
				potpvputils$moved = lastQuickMoved;
			}
			return;
		}
		if (doubleclick && emptied == slot && before == moved && !before.isEmpty()) {
			lastQuickMoved = before;
			potpvputils$kept = true;
		}
	}

	@Inject(method = "mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z", at = @At("HEAD"), require = 0)
	private void potpvputils$releaseHead(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
		// The release loop works on the storage under the mouse: if the mouse left the storage's slots, do what vanilla does (nothing).
		if (potpvputils$kept && !potpvputils$storage(potpvputils$slot(getHoveredSlot()))) potpvputils$drop();
	}

	@Inject(method = "mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z", at = @At("RETURN"), require = 0)
	private void potpvputils$releaseReturn(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
		potpvputils$drop();
	}
}
