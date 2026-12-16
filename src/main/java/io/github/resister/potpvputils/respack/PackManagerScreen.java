package io.github.resister.potpvputils.respack;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.resister.potpvputils.FolderOpener;
import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.PotPvPUtilsConfig;
import io.github.resister.potpvputils.mixin.PackAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

// PotPvPUtils' resource pack screen (CheatBreaker/Lunar style), opened instead of vanilla's (GuiMixin).
// Left: available packs, in folders (Back row + folder rows + packs), or search results from the folder you're in
// and the folders inside it (from the top folder: every pack).
// Right: selected packs, top = highest priority.
// - Click a pack's icon (or double-click its name) to move it to the other list.
// - Drag a pack by its name: up/down in the right list to reorder, left -> right to enable at that spot,
//   right -> left to disable.
// - Hold Shift over a pack in the left list: red X = move the pack file to the trash (asks first).
// - Drop zips / pack folders from your file manager onto the window: copied into the folder you're in.
// - Background (Normal / Transparent), Clear Glass and String buttons, Open Pack Folder, Done.
// Done or Esc applies the packs the same way vanilla does (repository.setSelected + vanilla's own "output").
public class PackManagerScreen extends Screen {

	private static final int ROW = 36;
	private static final int ICON = 32;
	private static final int LIST_W = 200;
	private static final int DRAG_THRESHOLD = 4;

	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFF9A9A9A;
	private static final int RED = 0xFFFF5555;
	private static final int YELLOW = 0xFFFFFF55;

	private static final Set<String> VANILLA_PACKS = Set.of("vanilla", "programmer_art", "high_contrast");

	// The folder you're in. Kept when you come back from the delete question (same screen), but every fresh
	// opening of the pack screen starts at the top (see the constructor).
	private static Path currentFolder = Path.of("");

	private enum Kind { PACK, FOLDER, BACK }

	private record Row(Kind kind, Pack pack, Path folder, int count) {
	}

	private final Screen parent;
	private final PackRepository repository;
	private final Consumer<PackRepository> output;
	private final Path packDir;

	// Display order: top = highest priority (the reverse of the repository's order)
	private final List<Pack> selected = new ArrayList<>();
	private final List<Pack> available = new ArrayList<>();

	private List<Row> leftRows = List.of();
	private List<Row> rightRows = List.of();
	private double leftScroll;
	private double rightScroll;
	// Scrollbar being dragged: 0 none, 1 left list, 2 right list
	private int barDrag;
	private double barGrab;

	private String search = "";
	private EditBox searchBox;
	private Button backgroundButton;
	private Button glassButton;
	private Button stringButton;

	// Drag state
	private Row pressedRow;
	private boolean pressedLeft;
	private double pressX;
	private double pressY;
	private boolean dragging;

	private String status;
	private int statusColor;
	private long statusUntil;

	public PackManagerScreen(Screen parent, PackRepository repository, Consumer<PackRepository> output, Path packDir) {
		super(Component.translatable("resourcePack.title"));
		this.parent = parent;
		this.repository = repository;
		this.output = output;
		this.packDir = packDir;
		currentFolder = Path.of(""); // fresh opening: start at the top folder
		List<String> ids = new ArrayList<>(repository.getSelectedIds());
		if (PackFolderState.changed(packDir)) repository.reload();
		loadFromRepository(ids);
	}

	// ids: selected pack ids, lowest priority first (repository order)
	private void loadFromRepository(List<String> ids) {
		selected.clear();
		available.clear();
		Set<String> chosen = new HashSet<>();
		for (String id : ids) {
			Pack pack = repository.getPack(id);
			if (pack != null && chosen.add(id)) selected.add(pack);
		}
		// Required packs that weren't selected yet (vanilla adds those too)
		for (Pack pack : repository.getAvailablePacks()) {
			if (pack.isRequired() && chosen.add(pack.getId())) selected.add(0, pack);
		}
		Collections.reverse(selected);
		for (Pack pack : repository.getAvailablePacks()) {
			if (!chosen.contains(pack.getId())) available.add(pack);
		}
	}

	private List<String> selectedIdsLowFirst() {
		List<String> ids = new ArrayList<>();
		for (int i = selected.size() - 1; i >= 0; i--) ids.add(selected.get(i).getId());
		return ids;
	}

	private void reloadKeepingSelection() {
		List<String> ids = selectedIdsLowFirst();
		repository.reload();
		PackFolderState.markReloaded(packDir);
		loadFromRepository(ids);
		refresh();
	}

	// ---------- layout ----------

	private int leftX() {
		return this.width / 2 - 4 - LIST_W;
	}

	private int rightX() {
		return this.width / 2 + 4;
	}

	private int listTop() {
		return 32;
	}

	private int listBottom() {
		return this.height - 100;
	}

	@Override
	protected void init() {
		SdlDrops.clear(); // ignore anything dropped on other screens
		int lx = leftX();
		int rx = rightX();

		searchBox = new EditBox(this.font, lx, this.height - 72, LIST_W, 20, Component.literal("Search"));
		searchBox.setHint(Component.literal("Search..."));
		searchBox.setValue(search);
		searchBox.setResponder(text -> {
			search = text;
			leftScroll = 0;
			refresh();
		});
		addRenderableWidget(searchBox);

		backgroundButton = addRenderableWidget(Button.builder(Component.literal(backgroundLabel()), b -> {
			config().setOption("packBackground", "Transparent".equals(config().packBackground) ? "Normal" : "Transparent");
			b.setMessage(Component.literal(backgroundLabel()));
		}).bounds(rx, this.height - 96, LIST_W, 20).build());

		glassButton = addRenderableWidget(Button.builder(Component.literal(glassLabel()), b -> {
			String now = config().clearGlass;
			config().setOption("clearGlass", "Off".equals(now) ? "Regular" : "Regular".equals(now) ? "All" : "Off");
			b.setMessage(Component.literal(glassLabel()));
		}).bounds(rx, this.height - 72, 118, 20).build());

		stringButton = addRenderableWidget(Button.builder(Component.literal(stringLabel()), b -> {
			String now = config().stringMode;
			config().setOption("stringMode", "Off".equals(now) ? "Red" : "Red".equals(now) ? "Flashing" : "Off");
			b.setMessage(Component.literal(stringLabel()));
		}).bounds(rx + 122, this.height - 72, 78, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("pack.openFolder"), b -> FolderOpener.open(currentFolderDir()))
			.bounds(lx, this.height - 48, LIST_W, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
			.bounds(rx, this.height - 48, LIST_W, 20).build());

		refresh();
	}

	private static PotPvPUtilsConfig config() {
		return PotPvPUtils.config;
	}

	private static String backgroundLabel() {
		return "Background: " + config().packBackground;
	}

	private static String glassLabel() {
		return "Clear Glass: " + config().clearGlass;
	}

	private static String stringLabel() {
		String mode = config().stringMode;
		return "String: " + ("Red".equals(mode) ? "RED" : "Flashing".equals(mode) ? "FLASH" : "OFF");
	}

	// ---------- lists ----------

	private boolean shown(Pack pack) {
		if (config().showModPacks) return true;
		String id = pack.getId();
		return id.startsWith("file/") || VANILLA_PACKS.contains(id);
	}

	// Folder of a pack, relative to the resourcepacks folder ("" = top). Non-file packs live at the top.
	private Path folderOf(Pack pack) {
		Path file = PackFiles.get(pack.getId());
		if (file == null) return Path.of("");
		try {
			Path parent = packDir.toAbsolutePath().normalize().relativize(file.getParent());
			return parent.toString().isEmpty() || parent.startsWith("..") ? Path.of("") : parent;
		} catch (Exception e) {
			return Path.of("");
		}
	}

	private Path currentFolderDir() {
		return packDir.resolve(currentFolder.toString());
	}

	private static String plainTitle(Pack pack) {
		return pack.getTitle().getString();
	}

	private void refresh() {
		List<Row> right = new ArrayList<>();
		for (Pack pack : selected) {
			if (shown(pack)) right.add(new Row(Kind.PACK, pack, null, 0));
		}

		List<Row> left = new ArrayList<>();
		List<Pack> sorted = new ArrayList<>();
		for (Pack pack : available) {
			if (shown(pack)) sorted.add(pack);
		}
		sorted.sort(Comparator.comparing(p -> plainTitle(p).toLowerCase(Locale.ROOT)));

		String query = search.trim().toLowerCase(Locale.ROOT);
		if (!query.isEmpty()) {
			// Only the folder you're in and the folders inside it (from the top folder: everything)
			boolean top = currentFolder.toString().isEmpty();
			for (Pack pack : sorted) {
				if (!top) {
					Path folder = folderOf(pack);
					if (!folder.equals(currentFolder) && !isInside(folder, currentFolder)) continue;
				}
				if (plainTitle(pack).toLowerCase(Locale.ROOT).contains(query) || pack.getId().toLowerCase(Locale.ROOT).contains(query)) {
					left.add(new Row(Kind.PACK, pack, null, 0));
				}
			}
		} else {
			// Folder we were in may have gone (packs moved / deleted): fall back to the nearest one that has packs
			if (!currentFolder.toString().isEmpty()) {
				left.add(new Row(Kind.BACK, null, currentFolder.getParent() == null ? Path.of("") : currentFolder.getParent(), 0));
			}
			TreeMap<String, Integer> subfolders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
			List<Row> packsHere = new ArrayList<>();
			for (Pack pack : sorted) {
				Path folder = folderOf(pack);
				if (folder.equals(currentFolder)) {
					packsHere.add(new Row(Kind.PACK, pack, null, 0));
				} else if (isInside(folder, currentFolder)) {
					String child = folder.getName(currentFolder.toString().isEmpty() ? 0 : currentFolder.getNameCount()).toString();
					subfolders.merge(child, 1, Integer::sum);
				}
			}
			subfolders.forEach((name, count) -> left.add(new Row(Kind.FOLDER, null, currentFolder.resolve(name), count)));
			left.addAll(packsHere);
		}

		leftRows = left;
		rightRows = right;
		leftScroll = clampScroll(leftScroll, leftRows.size());
		rightScroll = clampScroll(rightScroll, rightRows.size());
	}

	private static boolean isInside(Path folder, Path parent) {
		if (parent.toString().isEmpty()) return !folder.toString().isEmpty();
		return folder.startsWith(parent) && folder.getNameCount() > parent.getNameCount();
	}

	private double clampScroll(double scroll, int rows) {
		double max = Math.max(0, rows * ROW + 4 - (listBottom() - listTop()));
		return Math.max(0, Math.min(scroll, max));
	}

	// Index of the row under the mouse, or -1
	private int rowAt(List<Row> rows, int x, double scroll, double mouseX, double mouseY) {
		if (mouseX < x || mouseX >= x + LIST_W || mouseY < listTop() || mouseY >= listBottom()) return -1;
		int i = (int) Math.floor((mouseY - listTop() - 2 + scroll) / ROW);
		return i >= 0 && i < rows.size() ? i : -1;
	}

	private int rowY(int index, double scroll) {
		return listTop() + 2 + index * ROW - (int) scroll;
	}

	private boolean overList(int x, double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + LIST_W && mouseY >= listTop() && mouseY < listBottom();
	}

	// Insert slot (0..rows) for a drop in the right list: rows whose middle is above the mouse
	private int rightSlot(double mouseY) {
		int slot = 0;
		for (int i = 0; i < rightRows.size(); i++) {
			if (rowY(i, rightScroll) + ROW / 2.0 < mouseY) slot++;
		}
		return slot;
	}

	// Visible slot -> index in `selected`, kept between fixed packs (like vanilla's Default at the bottom)
	private int realIndex(int slot) {
		int index;
		if (slot < rightRows.size()) index = selected.indexOf(rightRows.get(slot).pack());
		else index = rightRows.isEmpty() ? 0 : selected.indexOf(rightRows.get(rightRows.size() - 1).pack()) + 1;
		return clampToMovable(index);
	}

	private int clampToMovable(int index) {
		int low = 0;
		while (low < selected.size() && selected.get(low).isFixedPosition() && selected.get(low).getDefaultPosition() == Pack.Position.TOP) low++;
		int high = selected.size();
		while (high > low && selected.get(high - 1).isFixedPosition() && selected.get(high - 1).getDefaultPosition() == Pack.Position.BOTTOM) high--;
		return Math.max(low, Math.min(index, high));
	}

	// ---------- moving packs ----------

	private void select(Pack pack, int index) {
		if (!pack.getCompatibility().isCompatible() && !config().hideIncompatibleWarning) {
			this.minecraft.gui.setScreen(new ConfirmScreen(yes -> {
				if (yes) doSelect(pack, index);
				this.minecraft.gui.setScreen(this);
			}, Component.literal("Incompatible pack"), pack.getCompatibility().getDescription()));
			return;
		}
		doSelect(pack, index);
	}

	private void doSelect(Pack pack, int index) {
		if (!available.remove(pack)) return;
		selected.add(clampToMovable(index), pack);
		refresh();
	}

	private void unselect(Pack pack) {
		if (pack.isRequired() || !selected.remove(pack)) return;
		available.add(pack);
		refresh();
	}

	private void moveSelected(Pack pack, int slot) {
		if (pack.isFixedPosition()) return;
		int from = selected.indexOf(pack);
		if (from < 0) return;
		int to = realIndex(slot);
		selected.remove(from);
		if (to > from) to--;
		selected.add(clampToMovable(to), pack);
		refresh();
	}

	// ---------- deleting ----------

	private boolean canDelete(Pack pack) {
		return config().shiftDeletePacks && PackFiles.get(pack.getId()) != null;
	}

	private int deleteX(int listX) {
		return listX + LIST_W - 16;
	}

	private void confirmDelete(Pack pack) {
		Path file = PackFiles.get(pack.getId());
		if (file == null) return;
		String name = plainTitle(pack);
		this.minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) {
				if (PackTrash.moveToTrash(file.toFile())) {
					afterDelete(pack, "Moved " + name + " to the trash");
				} else {
					this.minecraft.gui.setScreen(new ConfirmScreen(really -> {
						if (really && PackTrash.deletePermanently(file.toFile())) afterDelete(pack, "Deleted " + name);
						this.minecraft.gui.setScreen(this);
					}, Component.literal("Couldn't move it to the trash"), Component.literal("Delete " + name + " permanently? This can't be undone.")));
					return;
				}
			}
			this.minecraft.gui.setScreen(this);
		}, Component.literal("Move " + name + " to the trash?"), Component.literal(file.getFileName().toString())));
	}

	private void afterDelete(Pack pack, String message) {
		PackFiles.remove(pack.getId());
		PackIcons.forget(pack.getId());
		available.remove(pack);
		reloadKeepingSelection();
		setStatus(message, 0xFF55FF55);
	}

	private void setStatus(String text, int color) {
		status = text;
		statusColor = color;
		statusUntil = System.currentTimeMillis() + 5000;
	}

	// ---------- input ----------

	// Scrollbar of a list (4 px wide area at its right edge, drawn 3 px; the delete X sits just left of it): top and height, or null when everything fits
	private int[] bar(int rows, double scroll) {
		int content = rows * ROW + 4, visible = listBottom() - listTop();
		if (content <= visible) return null;
		int height = Math.max(16, visible * visible / content);
		return new int[] { listTop() + (int) ((visible - height) * (scroll / (content - visible))), height };
	}

	private boolean startBarDrag(int list, int x, int rows, double scroll, double mx, double my) {
		if (mx < x + LIST_W - 4 || mx >= x + LIST_W || my < listTop() || my >= listBottom()) return false;
		int[] b = bar(rows, scroll);
		if (b == null) return false;
		barDrag = list;
		// Grabbed on the bar: keep that spot under the mouse; on the track: centre the bar on the mouse
		barGrab = my >= b[0] && my < b[0] + b[1] ? my - b[0] : b[1] / 2.0;
		dragBar(my);
		return true;
	}

	private void dragBar(double my) {
		boolean left = barDrag == 1;
		int rows = (left ? leftRows : rightRows).size();
		int[] b = bar(rows, left ? leftScroll : rightScroll);
		if (b == null) return;
		int visible = listBottom() - listTop(), content = rows * ROW + 4;
		double scroll = (my - barGrab - listTop()) / Math.max(1, visible - b[1]) * (content - visible);
		if (left) leftScroll = clampScroll(scroll, rows);
		else rightScroll = clampScroll(scroll, rows);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		double mx = event.x();
		double my = event.y();
		if (startBarDrag(1, leftX(), leftRows.size(), leftScroll, mx, my) || startBarDrag(2, rightX(), rightRows.size(), rightScroll, mx, my)) return true;

		int li = rowAt(leftRows, leftX(), leftScroll, mx, my);
		if (li >= 0) {
			Row row = leftRows.get(li);
			if (row.kind() == Kind.BACK || row.kind() == Kind.FOLDER) {
				currentFolder = row.folder();
				leftScroll = 0;
				refresh();
				return true;
			}
			Pack pack = row.pack();
			int y = rowY(li, leftScroll);
			if (event.hasShiftDown() && canDelete(pack) && mx >= deleteX(leftX()) && my >= y + 2 && my < y + 14) {
				confirmDelete(pack);
				return true;
			}
			if (mx < leftX() + ICON + 2 || doubleClick) {
				select(pack, 0);
				return true;
			}
			startPress(row, true, mx, my);
			return true;
		}

		int ri = rowAt(rightRows, rightX(), rightScroll, mx, my);
		if (ri >= 0) {
			Pack pack = rightRows.get(ri).pack();
			if (mx < rightX() + ICON + 2 || doubleClick) {
				unselect(pack);
				return true;
			}
			if (!pack.isFixedPosition()) startPress(rightRows.get(ri), false, mx, my);
			return true;
		}
		return false;
	}

	private void startPress(Row row, boolean fromLeft, double x, double y) {
		if (!config().packDragReorder) return;
		pressedRow = row;
		pressedLeft = fromLeft;
		pressX = x;
		pressY = y;
		dragging = false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (barDrag != 0) {
			dragBar(event.y());
			return true;
		}
		if (pressedRow != null) {
			if (!dragging && Math.hypot(event.x() - pressX, event.y() - pressY) > DRAG_THRESHOLD) dragging = true;
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (barDrag != 0) {
			barDrag = 0;
			return true;
		}
		if (pressedRow != null) {
			Row row = pressedRow;
			boolean wasDragging = dragging;
			pressedRow = null;
			dragging = false;
			if (wasDragging) drop(row, event.x(), event.y());
			return true;
		}
		return super.mouseReleased(event);
	}

	private void drop(Row row, double mx, double my) {
		Pack pack = row.pack();
		if (overList(rightX(), mx, my)) {
			int slot = rightSlot(my);
			if (pressedLeft) select(pack, realIndex(slot));
			else moveSelected(pack, slot);
		} else if (!pressedLeft && overList(leftX(), mx, my)) {
			unselect(pack);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (overList(leftX(), mouseX, mouseY)) {
			leftScroll = clampScroll(leftScroll - vertical * ROW / 2.0, leftRows.size());
			return true;
		}
		if (overList(rightX(), mouseX, mouseY)) {
			rightScroll = clampScroll(rightScroll - vertical * ROW / 2.0, rightRows.size());
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		if (!config().dropPackFiles) return;
		// Prefer the paths copied straight from SDL (Minecraft's own list is sometimes garbage, see SdlDrops)
		List<String> fromSdl = SdlDrops.take();
		if (!fromSdl.isEmpty()) {
			List<Path> good = new ArrayList<>();
			for (String raw : fromSdl) {
				try {
					good.add(Path.of(raw));
				} catch (Exception ignored) {
					// Not a usable path
				}
			}
			if (!good.isEmpty()) files = good;
		}
		FileDrop.Result result = FileDrop.copyInto(files, currentFolderDir());
		if (result.added > 0) reloadKeepingSelection();
		if (!result.skipped.isEmpty()) {
			setStatus("Not a pack: " + String.join(", ", result.skipped), RED);
		} else if (result.added > 0) {
			setStatus("Added " + result.added + (result.added == 1 ? " pack" : " packs"), 0xFF55FF55);
		}
	}

	@Override
	public void onClose() {
		repository.setSelected(selectedIdsLowFirst());
		output.accept(repository);
		// The Options screen's output goes back to the Options screen itself; anything else, go back to where we came from
		if (this.minecraft.gui.screen() == this) this.minecraft.gui.setScreen(parent);
	}

	// Escape Closes Pack Screen: like 1.7/1.8, Escape applies the packs and goes straight back to the game
	// instead of the Options screen. Done still goes back to Options. Not on the title screen (nothing to go back to).
	// 1.4.1 didn't work: the Options screen reopens itself after applying the packs (probably once the pack reload
	// finishes, so after our setScreen(null)). Now Escape arms a redirect: GuiMixin turns any Options screen opened
	// afterwards into "back to the game", until something else opens (pause menu, chat, inventory) or 60 s pass.
	private static long escapeToGameUntil;

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE && config().packsEscapeToGame && this.minecraft.level != null) {
			PotPvPUtils.LOGGER.info("Escape Closes Pack Screen: Escape pressed, going back to the game");
			escapeToGameUntil = System.currentTimeMillis() + 60_000L;
			onClose();
			this.minecraft.gui.setScreen(null);
			return true;
		}
		return super.keyPressed(event);
	}

	// Called from GuiMixin for every setScreen
	public static Screen redirectAfterEscape(Screen next) {
		if (escapeToGameUntil == 0L) return next;
		if (System.currentTimeMillis() > escapeToGameUntil) {
			escapeToGameUntil = 0L;
			return next;
		}
		if (next instanceof OptionsScreen) {
			PotPvPUtils.LOGGER.info("Escape Closes Pack Screen: Options tried to reopen, staying in the game");
			return null;
		}
		if (next != null) escapeToGameUntil = 0L; // you opened something yourself: stop redirecting
		return next;
	}

	// ---------- drawing ----------

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if ("Transparent".equals(config().packBackground) && this.minecraft.level != null) {
			// The plain 1.8-style dark gradient over the world, no blur
			graphics.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);
			return;
		}
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		graphics.text(this.font, this.title.getString(), this.width / 2 - this.font.width(this.title.getString()) / 2, 8, WHITE, true);
		boolean shift = this.minecraft.hasShiftDown();
		drawList(graphics, leftRows, leftX(), leftScroll, Component.translatable("pack.available.title").getString(), mouseX, mouseY, true, shift);
		drawList(graphics, rightRows, rightX(), rightScroll, Component.translatable("pack.selected.title").getString(), mouseX, mouseY, false, shift);

		String label;
		int color = GRAY;
		if (status != null && System.currentTimeMillis() < statusUntil) {
			label = status;
			color = statusColor;
		} else if (!search.isBlank()) {
			label = (currentFolder.toString().isEmpty() ? "Search results" : "Search in " + currentFolder.toString().replace('\\', '/'))
				+ " (" + leftRows.size() + ")";
		} else if (currentFolder.toString().isEmpty()) {
			label = "All packs";
		} else {
			label = "Folder: " + currentFolder.toString().replace('\\', '/');
		}
		graphics.text(this.font, this.font.plainSubstrByWidth(label, LIST_W), leftX(), this.height - 90, color, true);

		if (dragging && pressedRow != null) drawDrag(graphics, mouseX, mouseY);
	}

	private void drawList(GuiGraphicsExtractor graphics, List<Row> rows, int x, double scroll, String header,
			int mouseX, int mouseY, boolean left, boolean shift) {
		int top = listTop();
		int bottom = listBottom();
		graphics.text(this.font, header, x + LIST_W / 2 - this.font.width(header) / 2, top - 12, WHITE, true);
		graphics.fill(x, top, x + LIST_W, bottom, 0x66000000);

		graphics.enableScissor(x, top, x + LIST_W, bottom);
		int hovered = rowAt(rows, x, scroll, mouseX, mouseY);
		for (int i = 0; i < rows.size(); i++) {
			int y = rowY(i, scroll);
			if (y + ROW < top || y > bottom) continue;
			Row row = rows.get(i);
			boolean hover = i == hovered && !dragging;
			if (hover) graphics.fill(x, y, x + LIST_W, y + ROW, 0x30FFFFFF);
			if (dragging && pressedRow != null && row.pack() != null && row.pack() == pressedRow.pack()) {
				graphics.fill(x, y, x + LIST_W, y + ROW, 0x40FFFF55);
			}
			switch (row.kind()) {
				case PACK -> drawPack(graphics, row.pack(), x, y, hover, mouseX, left, shift);
				case FOLDER -> drawFolder(graphics, x, y, row.folder().getFileName().toString(),
					row.count() + (row.count() == 1 ? " pack" : " packs"));
				case BACK -> drawFolder(graphics, x, y, ".. Back",
					row.folder().toString().isEmpty() ? "Up to all packs" : "Up to " + row.folder().getFileName());
			}
		}

		// Scrollbar
		int content = rows.size() * ROW + 4;
		int visible = bottom - top;
		if (content > visible) {
			int barHeight = Math.max(16, visible * visible / content);
			int barY = top + (int) ((visible - barHeight) * (scroll / (content - visible)));
			graphics.fill(x + LIST_W - 3, barY, x + LIST_W, barY + barHeight, 0xC0FFFFFF);
		}
		graphics.disableScissor();
	}

	private void drawPack(GuiGraphicsExtractor graphics, Pack pack, int x, int y, boolean hover, int mouseX, boolean left, boolean shift) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, PackIcons.get(pack), x + 2, y + 2, 0.0F, 0.0F, ICON, ICON, ICON, ICON);
		// "compatible" here = draw it normally (Hide Incompatible Warning shows old packs like any other pack)
		boolean compatible = pack.getCompatibility().isCompatible() || config().hideIncompatibleWarning;
		if (hover && mouseX < x + ICON + 2) {
			// Icon hover: show which way a click moves it
			graphics.fill(x + 2, y + 2, x + 2 + ICON, y + 2 + ICON, 0xA0000000);
			String arrow = left ? ">" : "<";
			graphics.text(this.font, arrow, x + 2 + ICON / 2 - this.font.width(arrow) / 2, y + 2 + ICON / 2 - 4, WHITE, true);
		}

		int textX = x + ICON + 6;
		int textWidth = LIST_W - ICON - 10;
		boolean showDelete = left && shift && hover && canDelete(pack);
		if (showDelete) textWidth -= 14;
		graphics.text(this.font, this.font.plainSubstrByWidth(plainTitle(pack), textWidth), textX, y + 3, compatible ? WHITE : RED, true);

		String description = compatible ? description(pack) : pack.getCompatibility().getDescription().getString();
		List<String> lines = wrap(description, LIST_W - ICON - 10, 2);
		for (int i = 0; i < lines.size(); i++) {
			graphics.text(this.font, lines.get(i), textX, y + 14 + i * 10, compatible ? GRAY : RED, true);
		}

		if (showDelete) {
			int dx = deleteX(x);
			graphics.fill(dx, y + 2, dx + 12, y + 14, 0xFFC03030);
			graphics.text(this.font, "x", dx + 6 - this.font.width("x") / 2, y + 4, WHITE, true);
		}
	}

	private static String description(Pack pack) {
		try {
			return ((PackAccessor) pack).potpvputils$getMetadata().description().getString();
		} catch (Throwable t) {
			return "";
		}
	}

	private void drawFolder(GuiGraphicsExtractor graphics, int x, int y, String name, String detail) {
		// Simple folder icon drawn with rectangles
		int ix = x + 4;
		int iy = y + 6;
		graphics.fill(ix, iy, ix + 11, iy + 4, 0xFFB08830);
		graphics.fill(ix, iy + 3, ix + 28, iy + 24, 0xFFD8A840);
		graphics.fill(ix + 1, iy + 6, ix + 27, iy + 23, 0xFFE8BC50);
		int textX = x + ICON + 6;
		graphics.text(this.font, this.font.plainSubstrByWidth(name, LIST_W - ICON - 10), textX, y + 3, YELLOW, true);
		graphics.text(this.font, detail, textX, y + 14, GRAY, true);
	}

	private void drawDrag(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (overList(rightX(), mouseX, mouseY)) {
			int slot = rightSlot(mouseY);
			int lineY = slot < rightRows.size() ? rowY(slot, rightScroll) : rowY(rightRows.size(), rightScroll);
			lineY = Math.max(listTop(), Math.min(lineY, listBottom()));
			graphics.fill(rightX(), lineY - 1, rightX() + LIST_W, lineY + 1, WHITE);
		} else if (!pressedLeft && overList(leftX(), mouseX, mouseY)) {
			graphics.fill(leftX(), listTop(), leftX() + LIST_W, listBottom(), 0x30FFFFFF);
		}
		String name = plainTitle(pressedRow.pack());
		graphics.text(this.font, this.font.plainSubstrByWidth(name, 160), mouseX + 8, mouseY - 4, YELLOW, true);
	}

	// Splits text into at most `maxLines` lines that fit `width` (the last one is cut off)
	private List<String> wrap(String text, int width, int maxLines) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\n")) {
			StringBuilder line = new StringBuilder();
			for (String word : paragraph.split(" ")) {
				String attempt = line.isEmpty() ? word : line + " " + word;
				if (this.font.width(attempt) <= width) {
					line.setLength(0);
					line.append(attempt);
				} else {
					if (!line.isEmpty()) lines.add(line.toString());
					if (lines.size() >= maxLines) return lines;
					line.setLength(0);
					line.append(this.font.plainSubstrByWidth(word, width));
				}
			}
			if (!line.isEmpty()) lines.add(line.toString());
			if (lines.size() >= maxLines) return lines.subList(0, maxLines);
		}
		return lines;
	}
}
