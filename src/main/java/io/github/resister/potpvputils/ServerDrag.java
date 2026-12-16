package io.github.resister.potpvputils;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.resister.potpvputils.mixin.JoinMultiplayerScreenAccessor;
import io.github.resister.potpvputils.mixin.MouseHandlerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

// Drag to Reorder Servers (like Lunar): press on a saved server's name (not its icon, which keeps vanilla's
// join/move arrows), move the mouse more than 4 px, and a white line shows where it will go. Release to drop.
// Near the top/bottom edge the list scrolls. Rows that aren't in your saved list (LAN servers, OneClient's
// featured servers) are ignored.
//
// Hooks (OnlineServerEntryMixin): the row's own mouseClicked (press) and extractContent (drawn every frame).
// Fabric's screen mouse events never fired here on OneClient (another mod takes the click first), so the
// release is found from MouseHandler.activeButton (MouseHandlerAccessor).
public final class ServerDrag {

	private static final int ICON_WIDTH = 32;
	private static final int DRAG_THRESHOLD = 4;
	private static final int EDGE = 12;
	private static final int SCROLL_STEP = 6;

	private static ServerData pressed;
	private static double pressY;
	private static boolean dragging;

	private ServerDrag() {
	}

	// Fresh state every time the server list opens
	public static void afterInit(Minecraft mc, Screen screen) {
		if (screen instanceof JoinMultiplayerScreen) reset();
	}

	private static boolean enabled() {
		return PotPvPUtils.config != null && PotPvPUtils.config.serverDragReorder;
	}

	private static void reset() {
		pressed = null;
		dragging = false;
	}

	// Called from the row's mouseClicked (before vanilla selects it)
	public static void onPress(ServerSelectionList.OnlineServerEntry entry, MouseButtonEvent event) {
		reset();
		if (!enabled() || event.button() != InputConstants.MOUSE_BUTTON_LEFT || event.hasShiftDown()) return;
		JoinMultiplayerScreen screen = screen();
		if (screen == null || indexOf(screen.getServers(), entry.getServerData()) < 0) return;
		if (event.x() < entry.getX() + ICON_WIDTH) return;
		pressed = entry.getServerData();
		pressY = event.y();
	}

	// Called every frame for every visible row; does its work once per frame, from the last visible row
	// (drawn after the others, so the line isn't covered by the next row's highlight)
	public static void onRowFrame(ServerSelectionList.OnlineServerEntry entry, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (pressed == null) return;
		JoinMultiplayerScreen screen = screen();
		ServerSelectionList list = screen == null ? null : list(screen);
		if (list == null) {
			reset();
			return;
		}
		List<ServerSelectionList.OnlineServerEntry> rows = savedRows(screen, list);
		ServerSelectionList.OnlineServerEntry lastVisible = null;
		for (ServerSelectionList.OnlineServerEntry row : rows) {
			if (row.getY() < list.getBottom() && row.getY() + row.getHeight() > list.getY()) lastVisible = row;
		}
		if (entry != lastVisible) return;

		Minecraft mc = Minecraft.getInstance();
		var held = ((MouseHandlerAccessor) mc.mouseHandler).potpvputils$getActiveButton();
		boolean buttonDown = held != null && held.button() == InputConstants.MOUSE_BUTTON_LEFT;
		if (!buttonDown) {
			if (dragging) drop(screen, list, rows, mouseY);
			reset();
			return;
		}
		if (!dragging && Math.abs(mouseY - pressY) > DRAG_THRESHOLD) {
			dragging = true;
		}
		if (dragging) drawDrag(mc, list, rows, graphics, mouseX, mouseY);
	}

	private static JoinMultiplayerScreen screen() {
		return Minecraft.getInstance().gui.screen() instanceof JoinMultiplayerScreen s ? s : null;
	}

	private static ServerSelectionList list(JoinMultiplayerScreen screen) {
		return ((JoinMultiplayerScreenAccessor) screen).potpvputils$getServerSelectionList();
	}

	// The saved-server rows, top to bottom (same order as the saved list)
	private static List<ServerSelectionList.OnlineServerEntry> savedRows(JoinMultiplayerScreen screen, ServerSelectionList list) {
		List<ServerSelectionList.OnlineServerEntry> rows = new ArrayList<>();
		ServerList servers = screen.getServers();
		for (Object child : list.children()) {
			if (child instanceof ServerSelectionList.OnlineServerEntry entry && indexOf(servers, entry.getServerData()) >= 0) {
				rows.add(entry);
			}
		}
		return rows;
	}

	private static int indexOf(ServerList servers, ServerData data) {
		for (int i = 0; i < servers.size(); i++) {
			if (servers.get(i) == data) return i;
		}
		return -1;
	}

	// Slot 0..rows.size(): how many rows have their middle above the mouse
	private static int slotAt(List<ServerSelectionList.OnlineServerEntry> rows, double mouseY) {
		int slot = 0;
		for (ServerSelectionList.OnlineServerEntry row : rows) {
			if (row.getY() + row.getHeight() / 2.0 < mouseY) slot++;
		}
		return slot;
	}

	private static void drawDrag(Minecraft mc, ServerSelectionList list, List<ServerSelectionList.OnlineServerEntry> rows,
			GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (rows.isEmpty()) return;

		// Scroll when holding near the top or bottom edge
		if (mouseY < list.getY() + EDGE) {
			list.setScrollAmount(list.scrollAmount() - SCROLL_STEP);
		} else if (mouseY > list.getBottom() - EDGE) {
			list.setScrollAmount(list.scrollAmount() + SCROLL_STEP);
		}

		int slot = slotAt(rows, mouseY);
		ServerSelectionList.OnlineServerEntry last = rows.get(rows.size() - 1);
		int lineY = slot < rows.size() ? rows.get(slot).getY() - 2 : last.getY() + last.getHeight();
		if (lineY >= list.getY() && lineY <= list.getBottom()) {
			int left = list.getRowLeft();
			graphics.fill(left, lineY - 1, left + list.getRowWidth(), lineY + 1, 0xFFFFFFFF);
		}
		graphics.text(mc.font, pressed.name, mouseX + 8, mouseY - 4, 0xFFFFFF55, true);
	}

	private static void drop(JoinMultiplayerScreen screen, ServerSelectionList list, List<ServerSelectionList.OnlineServerEntry> rows, double mouseY) {
		ServerList servers = screen.getServers();
		int from = indexOf(servers, pressed);
		if (from < 0) return;

		int slot = slotAt(rows, mouseY);
		int to = slot > from ? slot - 1 : slot;
		to = Math.max(0, Math.min(to, servers.size() - 1));
		if (to == from) return;

		// Same as vanilla's Shift+arrow moves, one step at a time (swap saves the list)
		int step = to > from ? 1 : -1;
		for (int i = from; i != to; i += step) {
			servers.swap(i, i + step);
		}
		servers.save();
		list.updateOnlineServers(servers);

		for (Object child : list.children()) {
			if (child instanceof ServerSelectionList.OnlineServerEntry entry && entry.getServerData() == pressed) {
				list.setSelected(entry);
				break;
			}
		}
	}
}
