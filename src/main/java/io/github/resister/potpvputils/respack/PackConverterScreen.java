package io.github.resister.potpvputils.respack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.resister.potpvputils.FolderOpener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// Pack Converter screen (settings > Resource Packs > Pack Converter): pick the folder with the 1.7 / 1.8 packs on the left
// and the folder the converted ones go to on the right (both inside resourcepacks, new folders can be made), then Convert.
// The left list shows the folder's subfolders, then its old packs with a checkbox each (all ticked at first).
// The packs are converted on the player's PC in the background (PackConverter); old packs are never changed.
public class PackConverterScreen extends Screen {

	private static final int COL_W = 200;
	private static final int ROW = 20;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int YELLOW = 0xFFFFFF55;
	private static final int GREEN = 0xFF55FF55;
	private static final int RED = 0xFFFF5555;

	// Remembered while the game runs (folders relative to resourcepacks, "" = the resourcepacks folder itself)
	private static Path fromRel = Path.of("");
	private static Path toRel = Path.of("");
	private static boolean subfolders = true;
	// Netherite made from the pack's diamond: darker, brighter, same, own colour, off
	private static final String[] NETHERITE = { "darker", "brighter", "same", "own", "off" };
	private static int netheriteMode;
	private static String netheriteColour = "";

	private final Screen parent;
	private final Path packDir;

	// Left list: folders (null = ".. Back"), then the old packs found (PACK rows)
	private enum Kind { BACK, FOLDER, PACK }

	private record Row(Kind kind, Path path) {
	}

	private List<Path> fromFolders = new ArrayList<>();
	private List<Row> fromRows = new ArrayList<>();
	private PackConverter.Scan shownScan;
	// Packs you unticked (everything starts ticked)
	private final Set<Path> unticked = new HashSet<>();
	private Button selectButton;
	// null entry = the ".. Back" row
	private List<Path> toRows = new ArrayList<>();
	private double fromScroll;
	private double toScroll;

	private volatile PackConverter.Scan scan;
	private volatile int scanId;
	private int toExisting;

	private Button convertButton;
	private Button subfoldersButton;
	private EditBox newFolderBox;
	private Button netheriteButton;
	private EditBox colourBox;

	private String message;
	private int messageColor = GRAY;

	public PackConverterScreen(Screen parent) {
		super(Component.literal("Pack Converter: 1.7 / 1.8 to " + PackConverter.VERSION));
		this.parent = parent;
		this.packDir = Minecraft.getInstance().getResourcePackDirectory();
	}

	// Safe to call from the settings menu
	public static void open() {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> mc.gui.setScreen(new PackConverterScreen(mc.gui.screen())));
	}

	private int leftX() {
		return this.width / 2 - 4 - COL_W;
	}

	private int rightX() {
		return this.width / 2 + 4;
	}

	private int listTop() {
		return 52;
	}

	private int listBottom() {
		return this.height - 112;
	}

	private Path fromDir() {
		return packDir.resolve(fromRel.toString());
	}

	private Path toDir() {
		return packDir.resolve(toRel.toString());
	}

	@Override
	protected void init() {
		if (!Files.isDirectory(fromDir())) fromRel = Path.of("");
		if (!Files.isDirectory(toDir())) toRel = Path.of("");
		int lx = leftX();
		int rx = rightX();
		int below = listBottom() + 4;

		subfoldersButton = addRenderableWidget(Button.builder(Component.literal(subfoldersLabel()), b -> {
			subfolders = !subfolders;
			b.setMessage(Component.literal(subfoldersLabel()));
			rescan();
		}).bounds(lx, below, 128, 20).build());
		selectButton = addRenderableWidget(Button.builder(Component.literal("Select None"), b -> {
			PackConverter.Scan s = scan;
			if (s == null) return;
			if (unticked.isEmpty()) unticked.addAll(s.old());
			else unticked.clear();
		}).bounds(lx + 132, below, 68, 20).build());

		newFolderBox = new EditBox(this.font, rx, below, COL_W - 60, 20, Component.literal("New folder"));
		newFolderBox.setHint(Component.literal("New folder name..."));
		newFolderBox.setMaxLength(64);
		addRenderableWidget(newFolderBox);
		addRenderableWidget(Button.builder(Component.literal("Create"), b -> createFolder())
			.bounds(rx + COL_W - 56, below, 56, 20).build());

		convertButton = addRenderableWidget(Button.builder(Component.literal("Convert"), b -> convert())
			.bounds(lx, this.height - 28, 92, 20).build());
		netheriteButton = addRenderableWidget(Button.builder(Component.literal(""), b -> {
			netheriteMode = (netheriteMode + 1) % NETHERITE.length;
			layoutNetherite();
		}).bounds(lx + 96, this.height - 28, 104, 20).build());
		netheriteButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
			"Old packs have no netherite. This makes it from the pack's diamond tools and armour: darker, brighter, the same, "
				+ "or in a colour of your own (keeps the pack's shading). Off leaves the game's own netherite.")));
		colourBox = new EditBox(this.font, lx + 154, this.height - 28, 46, 20, Component.literal("Colour"));
		colourBox.setHint(Component.literal("#rrggbb"));
		colourBox.setMaxLength(7);
		colourBox.setValue(netheriteColour);
		colourBox.setResponder(v -> netheriteColour = v.trim());
		addRenderableWidget(colourBox);
		layoutNetherite();
		addRenderableWidget(Button.builder(Component.literal("Open Output Folder"), b -> FolderOpener.open(toDir()))
			.bounds(rx, this.height - 28, 98, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
			.bounds(rx + 102, this.height - 28, 98, 20).build());

		refreshFrom();
		refreshTo();
	}

	private void layoutNetherite() {
		String mode = NETHERITE[netheriteMode];
		boolean own = mode.equals("own");
		String label = switch (mode) { case "darker" -> "Netherite: Dark"; case "brighter" -> "Netherite: Bright"; case "same" -> "Netherite: Same";
			case "own" -> "Colour"; default -> "Netherite: Off"; };
		netheriteButton.setMessage(Component.literal(label));
		netheriteButton.setWidth(own ? 54 : 104);
		colourBox.setVisible(own);
		colourBox.active = own;
	}

	private static String subfoldersLabel() {
		return "Subfolders: " + (subfolders ? "ON" : "OFF");
	}

	// ---------- folders ----------

	// Folders inside dir that are not packs themselves
	private static List<Path> folders(Path dir, boolean top) {
		List<Path> rows = new ArrayList<>();
		if (!top) rows.add(null);
		try (Stream<Path> s = Files.list(dir)) {
			s.filter(Files::isDirectory)
				.filter(p -> !Files.isRegularFile(p.resolve("pack.mcmeta")))
				.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
				.forEach(rows::add);
		} catch (IOException ignored) {
			// Folder gone: just show nothing
		}
		return rows;
	}

	private void refreshFrom() {
		fromFolders = folders(fromDir(), fromRel.toString().isEmpty());
		fromScroll = 0;
		unticked.clear();
		rescan();
		buildFromRows();
	}

	// Folders first, then the packs from the latest scan
	private void buildFromRows() {
		List<Row> rows = new ArrayList<>();
		for (Path p : fromFolders) rows.add(new Row(p == null ? Kind.BACK : Kind.FOLDER, p));
		shownScan = scan;
		if (shownScan != null) for (Path p : shownScan.old()) rows.add(new Row(Kind.PACK, p));
		fromRows = rows;
	}

	private List<Path> ticked() {
		PackConverter.Scan s = scan;
		if (s == null) return List.of();
		List<Path> list = new ArrayList<>();
		for (Path p : s.old()) if (!unticked.contains(p)) list.add(p);
		return list;
	}

	// Pack name for the list: path inside the "from" folder, without .zip and colour codes
	private String packName(Path pack) {
		String name;
		try {
			name = fromDir().relativize(pack).toString().replace('\\', '/');
		} catch (IllegalArgumentException e) {
			name = pack.getFileName().toString();
		}
		return name.replaceAll("(?i)\\.zip$", "").replaceAll("\u00A7.", "");
	}

	private void refreshTo() {
		toRows = folders(toDir(), toRel.toString().isEmpty());
		toScroll = 0;
		toExisting = 0;
		try (Stream<Path> s = Files.list(toDir())) {
			toExisting = (int) s.filter(p -> p.getFileName().toString().endsWith("(" + PackConverter.VERSION + ").zip")).count();
		} catch (IOException ignored) {
			// Folder gone
		}
	}

	// Finds the old packs in the "from" folder on another thread (opening 300 zips takes a moment)
	private void rescan() {
		scan = null;
		int id = ++scanId;
		Path dir = fromDir();
		boolean sub = subfolders;
		Thread t = new Thread(() -> {
			PackConverter.Scan result = PackConverter.scan(dir, sub);
			if (id == scanId) scan = result;
		}, "PackConverter scan");
		t.setDaemon(true);
		t.start();
	}

	private void createFolder() {
		String name = newFolderBox.getValue().trim().replaceAll("[/\\\\:*?\"<>|]", "");
		if (name.isEmpty() || name.equals(".") || name.equals("..")) {
			setMessage("Type a folder name first", RED);
			return;
		}
		try {
			Files.createDirectories(toDir().resolve(name));
			toRel = toRel.resolve(name);
			newFolderBox.setValue("");
			refreshTo();
			if (fromRel.equals(toRel.getParent() == null ? Path.of("") : toRel.getParent())) refreshFrom();
			setMessage("Made the folder " + name, GREEN);
		} catch (IOException e) {
			setMessage("Couldn't make the folder: " + e.getMessage(), RED);
		}
	}

	private void convert() {
		List<Path> packs = ticked();
		if (packs.isEmpty()) return;
		String mode = NETHERITE[netheriteMode];
		if (mode.equals("own")) {
			String c = netheriteColour.toLowerCase(java.util.Locale.ROOT);
			if (!c.matches("#?[0-9a-f]{6}")) {
				setMessage("Netherite colour has to look like #c0392b", RED);
				return;
			}
			mode = c;
		}
		PackConverter.netherite = mode;
		if (PackConverter.start(packs, toDir())) setMessage("Starting...", YELLOW);
		else setMessage("Already converting", RED);
	}

	private void setMessage(String text, int color) {
		message = text;
		messageColor = color;
	}

	private static String shown(Path rel) {
		return "resourcepacks" + (rel.toString().isEmpty() ? "" : "/" + rel.toString().replace('\\', '/'));
	}

	@Override
	public void tick() {
		super.tick();
		PackConverter.Scan s = scan;
		if (s != shownScan) buildFromRows();
		int count = ticked().size();
		convertButton.active = !PackConverter.running && count > 0;
		convertButton.setMessage(Component.literal(PackConverter.running ? "Converting..."
			: s == null ? "Convert" : "Convert (" + count + ")"));
		selectButton.active = s != null && !s.old().isEmpty();
		selectButton.setMessage(Component.literal(unticked.isEmpty() ? "Select None" : "Select All"));
		if (PackConverter.running) {
			setMessage(PackConverter.progress, YELLOW);
		} else {
			String done = PackConverter.takeFinished();
			if (done != null) {
				setMessage(done + " into " + shown(toRel), GREEN);
				refreshTo();
			}
		}
	}

	// ---------- input ----------

	private int rowAt(List<?> rows, int x, double scroll, double mx, double my) {
		if (mx < x || mx >= x + COL_W || my < listTop() || my >= listBottom()) return -1;
		int i = (int) ((my - listTop() + scroll) / ROW);
		return i >= 0 && i < rows.size() ? i : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		int fi = rowAt(fromRows, leftX(), fromScroll, event.x(), event.y());
		if (fi >= 0) {
			Row row = fromRows.get(fi);
			if (row.kind() == Kind.PACK) {
				if (!unticked.remove(row.path())) unticked.add(row.path());
			} else {
				fromRel = row.kind() == Kind.BACK ? parentOf(fromRel) : packDir.relativize(row.path());
				refreshFrom();
			}
			return true;
		}
		int ti = rowAt(toRows, rightX(), toScroll, event.x(), event.y());
		if (ti >= 0) {
			Path row = toRows.get(ti);
			toRel = row == null ? parentOf(toRel) : packDir.relativize(row);
			refreshTo();
			return true;
		}
		return false;
	}

	private static Path parentOf(Path rel) {
		Path p = rel.getParent();
		return p == null ? Path.of("") : p;
	}

	private double clampScroll(double scroll, int rows) {
		double max = Math.max(0, rows * ROW - (listBottom() - listTop()));
		return Math.max(0, Math.min(max, scroll));
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (mouseY >= listTop() && mouseY < listBottom()) {
			if (mouseX >= leftX() && mouseX < leftX() + COL_W) {
				fromScroll = clampScroll(fromScroll - vertical * ROW, fromRows.size());
				return true;
			}
			if (mouseX >= rightX() && mouseX < rightX() + COL_W) {
				toScroll = clampScroll(toScroll - vertical * ROW, toRows.size());
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	// ---------- drawing ----------

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
		String title = this.title.getString();
		graphics.text(this.font, title, this.width / 2 - this.font.width(title) / 2, 8, WHITE, true);

		int lx = leftX();
		int rx = rightX();
		drawFromColumn(graphics, lx, mouseX, mouseY);
		drawColumn(graphics, rx, "Put the " + PackConverter.VERSION + " packs in", toRel, toRows, toScroll, mouseX, mouseY);

		int infoY = listBottom() + 30;
		PackConverter.Scan s = scan;
		String found = s == null ? "Looking for packs..."
			: ticked().size() + " of " + s.old().size() + " old packs ticked" + (s.newer() > 0 ? " (" + s.newer() + " newer left out)" : "");
		graphics.text(this.font, this.font.plainSubstrByWidth(found, COL_W), lx, infoY, s != null && !s.old().isEmpty() ? WHITE : GRAY, true);
		graphics.text(this.font, this.font.plainSubstrByWidth(toExisting + " converted " + (toExisting == 1 ? "pack" : "packs") + " in this folder", COL_W),
			rx, infoY, GRAY, true);

		// Progress bar + status
		int barY = this.height - 54;
		int barW = COL_W * 2 + 8;
		if (PackConverter.running && PackConverter.totalCount > 0) {
			graphics.fill(lx, barY + 12, lx + barW, barY + 16, 0x66000000);
			graphics.fill(lx, barY + 12, lx + barW * PackConverter.doneCount / PackConverter.totalCount, barY + 16, 0xFF55FF55);
		}
		String status = message != null ? message
			: "Old packs aren't changed. The new ones are named \"<pack> (" + PackConverter.VERSION + ").zip\".";
		graphics.text(this.font, this.font.plainSubstrByWidth(status, barW), lx, barY, message != null ? messageColor : GRAY, true);
	}

	private void drawFromColumn(GuiGraphicsExtractor graphics, int x, int mouseX, int mouseY) {
		int top = listTop();
		int bottom = listBottom();
		String header = "Convert packs from";
		graphics.text(this.font, header, x + COL_W / 2 - this.font.width(header) / 2, top - 26, WHITE, true);
		graphics.text(this.font, this.font.plainSubstrByWidth(shown(fromRel), COL_W), x, top - 12, YELLOW, true);
		graphics.fill(x, top, x + COL_W, bottom, 0x66000000);
		graphics.enableScissor(x, top, x + COL_W, bottom);
		int hovered = rowAt(fromRows, x, fromScroll, mouseX, mouseY);
		for (int i = 0; i < fromRows.size(); i++) {
			int y = top + i * ROW - (int) fromScroll;
			if (y + ROW < top || y > bottom) continue;
			if (i == hovered) graphics.fill(x, y, x + COL_W, y + ROW, 0x30FFFFFF);
			Row row = fromRows.get(i);
			if (row.kind() == Kind.PACK) {
				boolean on = !unticked.contains(row.path());
				// Checkbox
				graphics.fill(x + 5, y + 5, x + 15, y + 15, 0xFFAAAAAA);
				graphics.fill(x + 6, y + 6, x + 14, y + 14, 0xFF202020);
				if (on) graphics.fill(x + 8, y + 8, x + 12, y + 12, GREEN);
				graphics.text(this.font, this.font.plainSubstrByWidth(packName(row.path()), COL_W - 28), x + 24, y + 6, on ? WHITE : GRAY, true);
			} else {
				graphics.fill(x + 4, y + 6, x + 10, y + 8, 0xFFE8B84A);
				graphics.fill(x + 4, y + 7, x + 18, y + 16, 0xFFE8B84A);
				String name = row.kind() == Kind.BACK ? ".. Back" : row.path().getFileName().toString();
				graphics.text(this.font, this.font.plainSubstrByWidth(name, COL_W - 28), x + 24, y + 6, row.kind() == Kind.BACK ? YELLOW : WHITE, true);
			}
		}
		graphics.disableScissor();
	}

	private void drawColumn(GuiGraphicsExtractor graphics, int x, String header, Path rel, List<Path> rows, double scroll, int mouseX, int mouseY) {
		int top = listTop();
		int bottom = listBottom();
		graphics.text(this.font, header, x + COL_W / 2 - this.font.width(header) / 2, top - 26, WHITE, true);
		graphics.text(this.font, this.font.plainSubstrByWidth(shown(rel), COL_W), x, top - 12, YELLOW, true);
		graphics.fill(x, top, x + COL_W, bottom, 0x66000000);
		graphics.enableScissor(x, top, x + COL_W, bottom);
		int hovered = rowAt(rows, x, scroll, mouseX, mouseY);
		for (int i = 0; i < rows.size(); i++) {
			int y = top + i * ROW - (int) scroll;
			if (y + ROW < top || y > bottom) continue;
			if (i == hovered) graphics.fill(x, y, x + COL_W, y + ROW, 0x30FFFFFF);
			Path row = rows.get(i);
			// Small folder icon
			graphics.fill(x + 4, y + 6, x + 10, y + 8, 0xFFE8B84A);
			graphics.fill(x + 4, y + 7, x + 18, y + 16, 0xFFE8B84A);
			String name = row == null ? ".. Back" : row.getFileName().toString();
			graphics.text(this.font, this.font.plainSubstrByWidth(name, COL_W - 28), x + 24, y + 6, row == null ? YELLOW : WHITE, true);
		}
		if (rows.isEmpty() || (rows.size() == 1 && rows.get(0) == null)) {
			graphics.text(this.font, "No folders here", x + 24, top + (rows.isEmpty() ? 6 : ROW + 6), GRAY, true);
		}
		graphics.disableScissor();
	}
}
