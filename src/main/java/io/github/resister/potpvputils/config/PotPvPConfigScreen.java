package io.github.resister.potpvputils.config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.PotPvPUtilsConfig;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// Nexus Classic's own settings screen, on every client (on OneClient the right shift page shows the same settings
// too). Built from the annotations on PotPvPUtilsConfig: a tab row (General / Server List / Packs / Freelook / Servers)
// and the settings of the open tab in two columns. Switches and dropdowns are buttons that cycle, numbers are sliders,
// the description shows when hovering. Every change is saved right away. Opened from Mod Menu (ModMenuIntegration),
// the settings key, or the OneConfig page's "More" button.
public class PotPvPConfigScreen extends Screen {

	private static final String[] PAGES = {"General", "Server List", "Packs", "Freelook", "Servers"};

	// Servers page: remembered servers (drawn next to their Forget buttons)
	private record Row(String text, String detail, int x, int y) {
	}

	private final List<Row> rows = new ArrayList<>();
	private String rowsNote;
	private int rowsTop;

	private final Screen parent;
	private final int page;

	public PotPvPConfigScreen(Screen parent) {
		this(parent, 0);
	}

	// Open on a tab by its name ("Servers"...); unknown = the first tab
	public static PotPvPConfigScreen onPage(Screen parent, String name) {
		for (int i = 0; i < PAGES.length; i++) if (PAGES[i].equals(name)) return new PotPvPConfigScreen(parent, i);
		return new PotPvPConfigScreen(parent, 0);
	}

	private PotPvPConfigScreen(Screen parent, int page) {
		super(Component.literal("Nexus Classic"));
		this.parent = parent;
		this.page = page;
	}

	private static String pageOf(String subcategory) {
		switch (subcategory) {
			case "Server List": return "Server List";
			case "Resource Packs": return "Packs";
			case "Freelook": return "Freelook";
			case "Server Suggestions":
			case "Lunar Features": return "Servers";
			default: return "General";
		}
	}

	@Override
	protected void init() {
		PotPvPUtilsConfig config = PotPvPUtils.config;
		int cx = this.width / 2;

		// Tabs
		int tabW = 72, tabGap = 4;
		int tabsX = cx - (PAGES.length * tabW + (PAGES.length - 1) * tabGap) / 2;
		for (int i = 0; i < PAGES.length; i++) {
			int index = i;
			net.minecraft.client.gui.components.Button tab = net.minecraft.client.gui.components.Button.builder(
					Component.literal(PAGES[i]), b -> this.minecraft.gui.setScreen(new PotPvPConfigScreen(this.parent, index)))
				.bounds(tabsX + i * (tabW + tabGap), 20, tabW, 20).build();
			tab.active = i != this.page;
			this.addRenderableWidget(tab);
		}

		// Settings of this page, in declaration order; buttons (methods) after the fields
		List<Object> items = new ArrayList<>();
		for (Field f : PotPvPUtilsConfig.class.getFields()) {
			if (!PotPvPUtilsConfig.isSetting(f) || !PAGES[this.page].equals(pageOf(subcategoryOf(f)))) continue;
			// e.g. the Cooldowns position: with OneConfig the HUD editor places it
			if (PotPvPUtils.oneConfigHud && PotPvPUtilsConfig.withoutOneConfigOnly(f)) continue;
			items.add(f);
		}
		for (Method m : PotPvPUtilsConfig.class.getMethods()) {
			Button b = m.getAnnotation(Button.class);
			if (b != null && m.getParameterCount() == 0 && PAGES[this.page].equals(pageOf(b.subcategory()))) items.add(m);
		}

		int startY = 52, rowH = 24, colW = 150;
		for (int i = 0; i < items.size(); i++) {
			int x = (i % 2 == 0) ? cx - colW - 5 : cx + 5;
			int y = startY + (i / 2) * rowH;
			Object item = items.get(i);
			if (item instanceof Field f) this.addRenderableWidget(widgetFor(config, f, x, y, colW));
			else if (item instanceof Method m) this.addRenderableWidget(buttonFor(config, m, x, y, colW));
		}

		if ("Servers".equals(PAGES[this.page])) addServerRows(startY + ((items.size() + 1) / 2) * rowH + 8, colW);

		this.addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
				Component.translatable("gui.done"), b -> this.onClose())
			.bounds(cx - 100, this.height - 28, 200, 20).build());
	}

	// One row per remembered server: its name, what was chosen, and a Forget button
	private void addServerRows(int top, int colW) {
		this.rows.clear();
		this.rowsNote = null;
		this.rowsTop = top;
		io.github.resister.potpvputils.visuals.ServerMemory memory = io.github.resister.potpvputils.visuals.ServerVisuals.memory();
		List<io.github.resister.potpvputils.visuals.ServerMemory.Entry> entries = memory == null ? List.of() : memory.entries();
		int left = this.width / 2 - colW - 5;
		int rowH = 24;
		int fit = Math.max(0, (this.height - 40 - top) / rowH);
		if (entries.isEmpty()) {
			this.rowsNote = "No servers remembered yet. When a server recommends visual settings, you're asked first.";
		}
		for (int i = 0; i < entries.size() && i < fit; i++) {
			io.github.resister.potpvputils.visuals.ServerMemory.Entry e = entries.get(i);
			int y = top + i * rowH;
			String what = e.decision() == io.github.resister.potpvputils.visuals.ServerMemory.Decision.NEVER
				? "Never asks again"
				: "Uses " + e.settings().size() + (e.settings().size() == 1 ? " suggested setting" : " suggested settings");
			String name = e.name() == null || e.name().isBlank() ? e.key() : e.name();
			this.rows.add(new Row(name, what + " (" + e.key() + ")", left, y));
			String key = e.key();
			net.minecraft.client.gui.components.Button forget = net.minecraft.client.gui.components.Button.builder(Component.literal("Forget"), b -> {
					io.github.resister.potpvputils.visuals.ServerVisuals.forget(key);
					this.minecraft.gui.setScreen(new PotPvPConfigScreen(this.parent, this.page));
				})
				.bounds(this.width / 2 + colW + 5 - 60, y, 60, 20)
				.tooltip(Tooltip.create(Component.literal("Forget your choice for this server: it asks again next time. If its settings are in use right now, yours come back.")))
				.build();
			this.addRenderableWidget(forget);
		}
		if (entries.size() > fit) this.rowsNote = "and " + (entries.size() - fit) + " more (make the window bigger to see them)";
	}

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int maxW = 2 * 150 + 10 - 66;
		for (Row r : this.rows) {
			graphics.text(this.font, this.font.plainSubstrByWidth(r.text(), maxW), r.x(), r.y(), 0xFFFFFFFF, true);
			graphics.text(this.font, this.font.plainSubstrByWidth(r.detail(), maxW), r.x(), r.y() + 10, 0xFFAAAAAA, true);
		}
		if (this.rowsNote != null) {
			int y = this.rows.isEmpty() ? this.rowsTop + 6 : this.rows.get(this.rows.size() - 1).y() + 24;
			y = Math.min(y, this.height - 40); // small window: above Done, not behind it
			String text = this.font.plainSubstrByWidth(this.rowsNote, this.width - 20);
			graphics.text(this.font, text, this.width / 2 - this.font.width(text) / 2, y, 0xFFAAAAAA, true);
		}
	}

	private static String subcategoryOf(Field f) {
		if (f.isAnnotationPresent(Switch.class)) return f.getAnnotation(Switch.class).subcategory();
		if (f.isAnnotationPresent(Slider.class)) return f.getAnnotation(Slider.class).subcategory();
		if (f.isAnnotationPresent(Dropdown.class)) return f.getAnnotation(Dropdown.class).subcategory();
		return "General";
	}

	private static net.minecraft.client.gui.components.AbstractWidget widgetFor(PotPvPUtilsConfig config, Field f, int x, int y, int w) {
		NotInThisVersion missing = f.getAnnotation(NotInThisVersion.class);
		if (missing != null) {
			// Greyed out, its tooltip says why; the saved value stays as it is
			net.minecraft.client.gui.components.Button off = net.minecraft.client.gui.components.Button.builder(
					Component.literal(f.getAnnotation(Switch.class).title() + ": n/a"), b -> { })
				.bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(missing.value()))).build();
			off.active = false;
			return off;
		}
		Switch sw = f.getAnnotation(Switch.class);
		if (sw != null) {
			net.minecraft.client.gui.components.Button button = net.minecraft.client.gui.components.Button.builder(
					switchLabel(sw.title(), get(config, f)), b -> {
						boolean now = !(Boolean) get(config, f);
						config.setOption(f.getName(), now);
						b.setMessage(switchLabel(sw.title(), now));
					})
				.bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(sw.description()))).build();
			return button;
		}
		Dropdown dd = f.getAnnotation(Dropdown.class);
		if (dd != null) {
			return net.minecraft.client.gui.components.Button.builder(
					Component.literal(dd.title() + ": " + get(config, f)), b -> {
						String[] options = dd.options();
						String current = String.valueOf(get(config, f));
						int index = 0;
						for (int i = 0; i < options.length; i++) if (options[i].equals(current)) index = i;
						String next = options[(index + 1) % options.length];
						config.setOption(f.getName(), next);
						b.setMessage(Component.literal(dd.title() + ": " + next));
					})
				.bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(dd.description()))).build();
		}
		Slider sl = f.getAnnotation(Slider.class);
		SettingSlider slider = new SettingSlider(config, f, sl, x, y, w);
		slider.setTooltip(Tooltip.create(Component.literal(sl.description())));
		return slider;
	}

	private static net.minecraft.client.gui.components.Button buttonFor(PotPvPUtilsConfig config, Method m, int x, int y, int w) {
		Button b = m.getAnnotation(Button.class);
		return net.minecraft.client.gui.components.Button.builder(Component.literal(b.title()), btn -> {
				try {
					m.invoke(config);
				} catch (ReflectiveOperationException e) {
					PotPvPUtils.LOGGER.warn("Nexus Classic: {} failed ({})", b.title(), e.toString());
				}
				// Values may have changed (e.g. Reset Hurt Camera): redraw the page
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc.gui.screen() instanceof PotPvPConfigScreen screen) mc.gui.setScreen(new PotPvPConfigScreen(screen.parent, screen.page));
			})
			.bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(b.description()))).build();
	}

	private static Component switchLabel(String title, Object value) {
		return Component.literal(title + ": " + (Boolean.TRUE.equals(value) ? "ON" : "OFF"));
	}

	private static Object get(PotPvPUtilsConfig config, Field f) {
		try {
			return f.get(config);
		} catch (IllegalAccessException e) {
			return null;
		}
	}

	@Override
	public void onClose() {
		if (PotPvPUtils.config != null) PotPvPUtils.config.save();
		this.minecraft.gui.setScreen(this.parent);
	}

	// Number setting: 0..1 slider mapped to min..max, rounded to the step
	private static final class SettingSlider extends AbstractSliderButton {
		private final PotPvPUtilsConfig config;
		private final Field field;
		private final Slider info;

		SettingSlider(PotPvPUtilsConfig config, Field field, Slider info, int x, int y, int w) {
			super(x, y, w, 20, Component.empty(), toSlider(info, number(config, field)));
			this.config = config;
			this.field = field;
			this.info = info;
			this.updateMessage();
		}

		private static double number(PotPvPUtilsConfig config, Field field) {
			Object v = get(config, field);
			return v instanceof Number n ? n.doubleValue() : 0.0;
		}

		private static double toSlider(Slider info, double v) {
			double range = info.max() - info.min();
			return range <= 0 ? 0.0 : Math.max(0.0, Math.min(1.0, (v - info.min()) / range));
		}

		private double current() {
			double v = info.min() + this.value * (info.max() - info.min());
			double step = info.step() > 0 ? info.step() : 1.0;
			v = Math.round(v / step) * step;
			return Math.max(info.min(), Math.min(info.max(), v));
		}

		@Override
		protected void updateMessage() {
			if (this.info == null) return; // called by the super constructor before our fields are set
			double v = current();
			String text = (this.field.getType() == int.class) ? String.valueOf((int) Math.round(v))
				: String.format(Locale.ROOT, info.step() < 1 ? "%.1f" : "%.0f", v);
			this.setMessage(Component.literal(info.title() + ": " + text));
		}

		@Override
		protected void applyValue() {
			double v = current();
			Object boxed = (this.field.getType() == int.class) ? (Object) (int) Math.round(v) : (Object) (float) v;
			this.config.setOption(this.field.getName(), boxed);
		}
	}
}
