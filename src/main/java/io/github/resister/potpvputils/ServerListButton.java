package io.github.resister.potpvputils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;

// Pause menu changes (Lunar edition: no Server List button, Lunar's pause menu already has Multiplayer):
// - Hide Pause Menu Icons: hides the row of small icon buttons (Report Bugs, Feedback, Player Reporting, mod buttons...)
//   and closes the gap they leave, so the menu stays centred without an empty row.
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

		if (config.hidePauseIcons) hideIcons(screen, widgets);
		if (config.moveServerLinks) moveServerLinks(mc, screen, widgets);
	}

	// The icon row: the row with the most small square buttons (at least 2). Hide it and close the gap
	// (rows above move down half a row, rows below move up half a row, like vanilla centring).
	private static void hideIcons(Screen screen, List<AbstractWidget> widgets) {
		Map<Integer, List<AbstractWidget>> byRow = new HashMap<>();
		for (AbstractWidget widget : widgets) {
			if (widget.visible && widget.getWidth() <= ICON_SIZE && widget.getHeight() <= ICON_SIZE) {
				byRow.computeIfAbsent(widget.getY(), k -> new ArrayList<>()).add(widget);
			}
		}
		List<AbstractWidget> icons = new ArrayList<>();
		for (List<AbstractWidget> row : byRow.values()) if (row.size() > icons.size()) icons = row;
		if (icons.size() < 2) return;
		int iconRowY = icons.get(0).getY();

		for (AbstractWidget icon : icons) {
			icon.visible = false;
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
		if (links == null || !links.visible) return;
		int linksY = links.getY();
		for (AbstractWidget widget : widgets) {
			if (widget == links || !widget.visible) continue;
			if (widget.getY() < linksY) widget.setY(widget.getY() + ROW / 2);
			else if (widget.getY() > linksY) widget.setY(widget.getY() - ROW / 2);
		}
		int width = Math.max(90, mc.font.width(links.getMessage()) + 16);
		links.setWidth(width);
		links.setX(4);
		links.setY(screen.height - 24);
	}
}
