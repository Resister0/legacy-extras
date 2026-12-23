package io.github.resister.potpvputils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.contents.TranslatableContents;

// OptiFine 1.7 Options Menu (port of the 1.8.9 OptionsScreenMixin layout). Same spots as in 1.8.9, h6 = height / 6:
//   h6-12   FOV                | Online... / Difficulty (+ lock)
//   h6+42   Skin Customization | Accessibility
//   h6+66   Music & Sounds     | Language
//   h6+90   Video Settings     | Controls
//   h6+114  Resource Packs     | Chat Settings
//   h6+168  Done (centred)
// Hidden: Telemetry Data, Credits & Attribution (5 buttons on each side).
// Runs after init and every resize (Fabric AFTER_INIT), works out positions from scratch each time.
// Anything unexpected (a button missing, another mod's button in the way, screen too small): everything goes back.
public final class OptionsLayout {

	private OptionsLayout() {
	}

	private enum Kind {
		SKIN, SOUNDS, VIDEO, CONTROLS, LANGUAGE, CHAT, PACKS, ACCESSIBILITY, TELEMETRY, CREDITS, DONE
	}

	public static void afterInit(Minecraft mc, Screen screen) {
		if (!(screen instanceof OptionsScreen)) return;
		if (PotPvPUtils.config == null || !PotPvPUtils.config.cbOptionsLayout) return;

		List<AbstractWidget> widgets = Screens.getWidgets(screen);

		Map<Kind, AbstractWidget> byKind = new HashMap<>();
		List<AbstractWidget> unknown = new ArrayList<>();
		for (AbstractWidget w : widgets) {
			Kind kind = kindOf(w);
			if (kind != null) byKind.putIfAbsent(kind, w);
			else if (w.isVisible() && (w instanceof AbstractButton || w instanceof AbstractSliderButton)) unknown.add(w);
		}
		Kind[] needed = {Kind.SKIN, Kind.SOUNDS, Kind.VIDEO, Kind.CONTROLS, Kind.LANGUAGE, Kind.CHAT, Kind.PACKS, Kind.DONE};
		for (Kind k : needed) {
			if (!byKind.containsKey(k)) {
				PotPvPUtils.LOGGER.info("OptiFine 1.7 Options Menu skipped: button {} not found", k);
				return;
			}
		}

		int cx = screen.width / 2;
		int h6 = screen.height / 6;
		if (h6 + 168 + 20 > screen.height) return;

		// Top row = FOV + Online... / Difficulty (+ lock): the topmost buttons we don't know
		int topY = Integer.MAX_VALUE;
		for (AbstractWidget w : unknown) topY = Math.min(topY, w.getY());
		List<AbstractWidget> topRow = new ArrayList<>();
		for (AbstractWidget w : unknown) {
			if (w.getY() == topY) topRow.add(w);
		}
		if (topRow.isEmpty() || topRow.size() > 3) return;
		for (AbstractWidget w : topRow) {
			if (w.getX() < cx - 160 || w.getX() + w.getWidth() > cx + 160) return;
		}

		// Remember everything, to undo
		Map<AbstractWidget, int[]> original = new HashMap<>();
		for (AbstractWidget w : widgets) original.put(w, new int[] {w.getX(), w.getY(), w.isVisible() ? 1 : 0});

		List<AbstractWidget> moved = new ArrayList<>(topRow);
		int leftX = Integer.MAX_VALUE;
		int rightX = Integer.MAX_VALUE;
		for (AbstractWidget w : topRow) {
			if (w.getX() < cx) leftX = Math.min(leftX, w.getX());
			else rightX = Math.min(rightX, w.getX());
		}
		for (AbstractWidget w : topRow) {
			int x = w.getX() < cx ? w.getX() + (cx - 155) - leftX : w.getX() + (cx + 5) - rightX;
			w.setPosition(x, h6 - 12);
		}
		place(byKind.get(Kind.SKIN), cx - 155, h6 + 42, moved);
		// No Capes button in Nexus Classic: Accessibility takes that spot (5 buttons each side)
		place(byKind.get(Kind.ACCESSIBILITY), cx + 5, h6 + 42, moved);
		place(byKind.get(Kind.SOUNDS), cx - 155, h6 + 66, moved);
		place(byKind.get(Kind.LANGUAGE), cx + 5, h6 + 66, moved);
		place(byKind.get(Kind.VIDEO), cx - 155, h6 + 90, moved);
		place(byKind.get(Kind.CONTROLS), cx + 5, h6 + 90, moved);
		place(byKind.get(Kind.PACKS), cx - 155, h6 + 114, moved);
		place(byKind.get(Kind.CHAT), cx + 5, h6 + 114, moved);
		AbstractWidget done = byKind.get(Kind.DONE);
		place(done, cx - done.getWidth() / 2, h6 + 168, moved);

		List<AbstractWidget> hidden = new ArrayList<>();
		for (Kind k : new Kind[] {Kind.TELEMETRY, Kind.CREDITS}) {
			AbstractWidget w = byKind.get(k);
			if (w != null) {
				w.setVisible(false);
				hidden.add(w);
			}
		}

		// Another mod's button overlapping a moved one: put everything back
		for (AbstractWidget other : widgets) {
			if (!other.isVisible() || moved.contains(other) || hidden.contains(other)) continue;
			if (!(other instanceof AbstractButton || other instanceof AbstractSliderButton)) continue;
			for (AbstractWidget w : moved) {
				if (w.isVisible() && overlaps(w, other)) {
					for (Map.Entry<AbstractWidget, int[]> e : original.entrySet()) {
						e.getKey().setPosition(e.getValue()[0], e.getValue()[1]);
						e.getKey().setVisible(e.getValue()[2] == 1);
					}
					PotPvPUtils.LOGGER.info("OptiFine 1.7 Options Menu skipped: another mod's button is in the way ({})", other.getMessage().getString());
					return;
				}
			}
		}
	}

	private static Kind kindOf(AbstractWidget w) {
		String key = w.getMessage().getContents() instanceof TranslatableContents t ? t.getKey() : "";
		String text = w.getMessage().getString();
		switch (key) {
			case "options.skinCustomisation": return Kind.SKIN;
			case "options.sounds": return Kind.SOUNDS;
			case "options.video": return Kind.VIDEO;
			case "options.controls": return Kind.CONTROLS;
			case "options.language": return Kind.LANGUAGE;
			case "options.chat", "options.chat.title": return Kind.CHAT;
			case "options.resourcepack": return Kind.PACKS;
			case "options.accessibility", "options.accessibility.title": return Kind.ACCESSIBILITY;
			case "options.telemetry": return Kind.TELEMETRY;
			case "options.credits_and_attribution": return Kind.CREDITS;
			case "gui.done": return Kind.DONE;
			default: break;
		}
		// Fallback on the English text, in case a key differs in this version
		if (text.startsWith("Skin Custom")) return Kind.SKIN;
		if (text.startsWith("Music & Sounds")) return Kind.SOUNDS;
		if (text.startsWith("Video Settings")) return Kind.VIDEO;
		if (text.startsWith("Controls")) return Kind.CONTROLS;
		if (text.startsWith("Language")) return Kind.LANGUAGE;
		if (text.startsWith("Chat Settings")) return Kind.CHAT;
		if (text.startsWith("Resource Packs")) return Kind.PACKS;
		if (text.startsWith("Accessibility")) return Kind.ACCESSIBILITY;
		if (text.startsWith("Telemetry")) return Kind.TELEMETRY;
		if (text.startsWith("Credits")) return Kind.CREDITS;
		if (text.equals("Done")) return Kind.DONE;
		return null;
	}

	private static void place(AbstractWidget w, int x, int y, List<AbstractWidget> moved) {
		if (w == null) return;
		w.setPosition(x, y);
		if (!moved.contains(w)) moved.add(w);
	}

	private static boolean overlaps(AbstractWidget a, AbstractWidget b) {
		return a.getX() < b.getX() + b.getWidth() && a.getX() + a.getWidth() > b.getX()
			&& a.getY() < b.getY() + b.getHeight() && a.getY() + a.getHeight() > b.getY();
	}
}
