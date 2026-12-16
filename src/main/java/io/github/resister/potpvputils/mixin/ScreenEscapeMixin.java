package io.github.resister.potpvputils.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 1.8 Escape: in 1.8, Escape on any menu went straight back to the game. Here: Escape on Options and every menu
// inside it (Video, Controls, Sounds, Chat, ...), and the in-game Server List, closes it the normal way (so settings are saved) and then goes
// back to the game instead of the pause menu / Options. Only in a world; on the title screen Escape works normally.
// Screens that use Escape themselves (Key Binds while picking a key) handle it before calling this, so they still work.
// The pack screen does this itself (PackManagerScreen.keyPressed).
@Mixin(Screen.class)
public abstract class ScreenEscapeMixin {

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0)
	private void potpvputils$escapeToGame(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (event.key() != InputConstants.KEY_ESCAPE) return;
		if (PotPvPUtils.config == null || !PotPvPUtils.config.packsEscapeToGame) return;
		Screen self = (Screen) (Object) this;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !self.shouldCloseOnEsc() || !potpvputils$isOptionsMenu(self)) return;
		self.onClose();
		mc.gui.setScreen(null);
		cir.setReturnValue(true);
	}

	@org.spongepowered.asm.mixin.Unique
	private static boolean potpvputils$isOptionsMenu(Screen screen) {
		// The Server List opened from the pause menu (only reachable in a world, checked by the caller)
		if (screen instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen) return true;
		// Options and all its sub-screens
		return screen.getClass().getName().startsWith("net.minecraft.client.gui.screens.options.");
	}
}
