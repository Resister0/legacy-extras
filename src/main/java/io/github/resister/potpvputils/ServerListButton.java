package io.github.resister.potpvputils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

// Pause menu changes:
// - Server List Button (on servers; off by default except with OneConfig, since Lunar's pause menu has Multiplayer): a
//   full-width "Server List" button, in the icon row's place when the icons are hidden, like the 1.8.9 version.
// - Hide Pause Menu Icons: hides the row of small icon buttons (Report Bugs, Feedback, Player Reporting, mod buttons...).
//   Without a Server List button the gap they leave is closed, so the menu stays centred without an empty row.
// - Move Server Links: the "Server Links..." row (servers that send links) becomes a small bottom-left button.
// Picking a server in the list leaves the current one first (JoinMultiplayerScreenMixin).
public final class ServerListButton {

	private static final int ICON_SIZE = 24;
	private static final int ROW = 24;

	private ServerListButton() {
	}

	public static void afterInit(Minecraft mc, Screen screen) {
		if (!(screen instanceof PauseScreen)) return;
		PotPvPUtilsConfig config = PotPvPUtils.config;
		if (config == null) return;

		List<AbstractWidget> widgets = Screens.getWidgets(screen);
		// F3 + Esc shows no buttons at all
		if (widgets.isEmpty()) return;

		List<AbstractWidget> icons = iconRow(widgets);
		boolean serverList = config.serverListButton && mc.level != null && !mc.isLocalServer();
		if (serverList) addServerList(mc, screen, widgets, config.hidePauseIcons ? icons : List.of());
		else if (config.hidePauseIcons && !icons.isEmpty()) hideIcons(screen, widgets, icons);
		if (config.moveServerLinks) moveServerLinks(mc, screen, widgets);
	}

	// The icon row: the row with the most small square buttons (at least 2). Other small buttons elsewhere (a server's
	// links button, other mods' extras) don't stop it from being found; they're left alone.
	private static List<AbstractWidget> iconRow(List<AbstractWidget> widgets) {
		Map<Integer, List<AbstractWidget>> byRow = new HashMap<>();
		for (AbstractWidget widget : widgets) {
			if (widget.isVisible() && widget.getWidth() <= ICON_SIZE && widget.getHeight() <= ICON_SIZE) {
				byRow.computeIfAbsent(widget.getY(), k -> new ArrayList<>()).add(widget);
			}
		}
		List<AbstractWidget> icons = new ArrayList<>();
		for (List<AbstractWidget> row : byRow.values()) if (row.size() > icons.size()) icons = row;
		return icons.size() < 2 ? List.of() : icons;
	}

	// The Server List button: in the icon row's place when the icons are hidden, otherwise in the bottom full-width
	// button's place (Disconnect), which moves down a row. (From the old OneClient edition.)
	private static void addServerList(Minecraft mc, Screen screen, List<AbstractWidget> widgets, List<AbstractWidget> hiddenIcons) {
		AbstractWidget widest = null;
		for (AbstractWidget widget : widgets) {
			if (widget.isVisible() && (widest == null || widget.getWidth() > widest.getWidth())) widest = widget;
		}
		if (widest == null) return;
		int y;
		if (!hiddenIcons.isEmpty()) {
			for (AbstractWidget icon : hiddenIcons) {
				icon.setVisible(false);
				icon.active = false;
			}
			y = hiddenIcons.get(0).getY();
		} else {
			AbstractWidget bottom = null;
			for (AbstractWidget widget : widgets) {
				if (!widget.isVisible() || widget.getWidth() < 150) continue;
				if (bottom == null || widget.getY() > bottom.getY()) bottom = widget;
			}
			if (bottom == null) return;
			y = bottom.getY();
			bottom.setY(bottom.getY() + ROW);
		}
		widgets.add(Button.builder(Component.literal("Server List"), b -> mc.gui.setScreen(new JoinMultiplayerScreen(screen)))
			.bounds(widest.getX(), y, widest.getWidth(), 20)
			.build());
	}

	// Hide the icon row and close the gap (rows above move down half a row, rows below move up half a row, like
	// vanilla centring).
	private static void hideIcons(Screen screen, List<AbstractWidget> widgets, List<AbstractWidget> icons) {
		int iconRowY = icons.get(0).getY();
		for (AbstractWidget icon : icons) {
			icon.setVisible(false);
			icon.active = false;
		}
		int corner = screen.height - 30;
		for (AbstractWidget widget : widgets) {
			if (icons.contains(widget)) continue;
			// Leave corner buttons alone (Server Links already moved, Lunar's own extras)
			if (widget.getY() >= corner || widget.getX() < 20) continue;
			if (widget.getY() < iconRowY) widget.setY(widget.getY() + ROW / 2);
			else if (widget.getY() > iconRowY) widget.setY(widget.getY() - ROW / 2);
		}
	}

	// Servers with links get an extra full-width "Server Links..." row, which shifts the whole menu around.
	// Move it to a small button in the bottom-left corner and put the other rows back where they are on servers
	// without links (vanilla centres the menu, so rows above move down half a row and rows below move up half a row).
	private static void moveServerLinks(Minecraft mc, Screen screen, List<AbstractWidget> widgets) {
		AbstractWidget links = null;
		for (AbstractWidget widget : widgets) {
			if (widget.getMessage().getContents() instanceof TranslatableContents key && key.getKey().startsWith("menu.server_links")) {
				links = widget;
				break;
			}
		}
		if (links == null || !links.isVisible()) return;
		int linksY = links.getY();
		for (AbstractWidget widget : widgets) {
			if (widget == links || !widget.isVisible()) continue;
			if (widget.getY() < linksY) widget.setY(widget.getY() + ROW / 2);
			else if (widget.getY() > linksY) widget.setY(widget.getY() - ROW / 2);
		}
		int width = Math.max(90, mc.font.width(links.getMessage()) + 16);
		links.setWidth(width);
		links.setX(4);
		links.setY(screen.height - 24);
	}
}
