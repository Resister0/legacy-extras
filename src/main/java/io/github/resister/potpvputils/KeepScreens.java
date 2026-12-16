package io.github.resister.potpvputils;

import io.github.resister.potpvputils.respack.PackManagerScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;

// Keep Menus Open on World Change: when a server moves you to another world (lobby -> game etc.), Minecraft shows the
// loading screen, which throws away whatever menu was open. 26.3 brings chat back by itself, but not other menus.
// This remembers the open menu when the loading screen opens and puts it back when the loading screen closes.
//
// ONLY known menus are kept (allowlist): the pause menu (with its buttons), Options and everything inside it,
// the server list, and our pack screen. The first version kept "anything that isn't chat/inventory/loading", and
// remembered some invisible server/mod screen even with no menu open, leaving the game blurred and frozen after a
// world change. Hooked from GuiMixin (Gui.setScreen).
public final class KeepScreens {

	private static Screen remembered;

	private KeepScreens() {
	}

	private static boolean keepable(Screen screen) {
		if (screen == null) return false;
		if (screen instanceof PauseScreen pause) return !pause.children().isEmpty(); // F3+Esc pause has no buttons
		if (screen instanceof JoinMultiplayerScreen || screen instanceof PackManagerScreen) return true;
		// Options and all its sub-screens (Video, Controls, Key Binds, Sounds, Accessibility...)
		return screen.getClass().getName().startsWith("net.minecraft.client.gui.screens.options.");
	}

	// current = the screen open now, next = the screen about to be opened. Returns the screen to open instead.
	public static Screen onSetScreen(Screen current, Screen next) {
		if (PotPvPUtils.config == null || !PotPvPUtils.config.keepScreensOnWorldChange) {
			remembered = null;
			return next;
		}
		if (next instanceof LevelLoadingScreen) {
			if (!(current instanceof LevelLoadingScreen)) {
				remembered = keepable(current) ? current : null;
				if (remembered != null) PotPvPUtils.LOGGER.info("Keep menus: keeping {} through the world change", remembered.getClass().getName());
			}
			return next;
		}
		if (current instanceof LevelLoadingScreen) {
			Screen back = remembered;
			remembered = null;
			// Loading finished into the game: reopen the menu. If vanilla opens something else (chat, title screen
			// after a disconnect...), let it.
			if (back != null && next == null) return back;
			return next;
		}
		// Any other screen change: nothing to bring back any more
		if (next != null) remembered = null;
		return next;
	}
}
