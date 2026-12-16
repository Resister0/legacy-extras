package io.github.resister.potpvputils.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Server List button: the multiplayer screen was opened while still on a server (vanilla never does that).
// Joining a server from it leaves the current server first, then connects with a normal
// title screen -> server list behind it, so Cancel / Back after a failed connect lands somewhere sensible.
// Note: OneClient's BetterScreens also hooks join and leaves the server first, so usually level is already null here
// and vanilla connects with the list's own "back" screen (the old pause menu); GuiMixin turns that into the title screen.
@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin {

	@Inject(method = "join", at = @At("HEAD"), cancellable = true)
	private void potpvputils$leaveCurrentServer(ServerData server, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;

		boolean local = mc.isLocalServer();
		mc.level.disconnect(Component.empty());
		if (local) {
			mc.disconnectWithSavingScreen();
		} else {
			mc.disconnectWithProgressScreen();
		}
		ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(server.ip), server, false, null);
		ci.cancel();
	}
}
