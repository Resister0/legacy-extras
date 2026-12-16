package io.github.resister.potpvputils.visuals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// "<Server> recommends these visual settings: ... [Apply] [Not now] [Never]". Escape = Not now. Shows only the settings
// that would change, each as "Mod: Setting: yours -> suggested".
public final class SuggestionScreen extends Screen {

	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int MAX_LINES = 12;

	private final ServerVisuals.Pending pending;
	private final List<String> lines = new ArrayList<>();
	private boolean answered;

	SuggestionScreen(ServerVisuals.Pending pending) {
		super(Component.literal("Nexus Classic"));
		this.pending = pending;
		for (Map.Entry<String, Object> e : pending.plan().changes().entrySet()) {
			lines.add(ServerVisuals.describe(e.getKey(), e.getValue(), true));
		}
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int y = this.height - 52;
		this.addRenderableWidget(Button.builder(Component.literal("Apply"), b -> answer(0)).bounds(cx - 154, y, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Not now"), b -> answer(1)).bounds(cx - 50, y, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Never"), b -> answer(2)).bounds(cx + 54, y, 100, 20).build());
	}

	private void answer(int which) {
		if (!answered) {
			answered = true;
			if (which == 0) ServerVisuals.answerApply(pending);
			else if (which == 1) ServerVisuals.answerNotNow(pending);
			else ServerVisuals.answerNever(pending);
		}
		this.minecraft.gui.setScreen(null);
	}

	@Override
	public void onClose() {
		answer(1); // Escape = Not now
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		int cx = this.width / 2;
		int maxW = Math.min(this.width - 20, 360);
		int y = 24;
		center(graphics, "Nexus Classic", y, GRAY);
		y += 16;
		String head = pending.plan().changed()
			? pending.name() + " changed its recommended visual settings:"
			: pending.name() + " recommends these visual settings:";
		center(graphics, this.font.plainSubstrByWidth(head, maxW), y, WHITE);
		y += 14;
		String note = pending.suggestion().note();
		if (note != null) {
			for (String part : wrap(note, maxW)) {
				center(graphics, part, y, GRAY);
				y += 11;
			}
		}
		y += 6;
		int left = cx - maxW / 2;
		int shown = Math.min(lines.size(), MAX_LINES);
		for (int i = 0; i < shown; i++) {
			graphics.text(this.font, this.font.plainSubstrByWidth("• " + lines.get(i), maxW), left, y, WHITE, true);
			y += 11;
		}
		if (lines.size() > shown) {
			graphics.text(this.font, "and " + (lines.size() - shown) + " more", left, y, GRAY, true);
		}
		int fy = this.height - 76;
		center(graphics, this.font.plainSubstrByWidth("Nothing changes unless you press Apply. Your own settings come back when you leave.", this.width - 20), fy, GRAY);
		center(graphics, this.font.plainSubstrByWidth("Change it later: Nexus Classic settings, Servers.", this.width - 20), fy + 11, GRAY);
	}

	private void center(GuiGraphicsExtractor graphics, String text, int y, int color) {
		graphics.text(this.font, text, this.width / 2 - this.font.width(text) / 2, y, color, true);
	}

	private List<String> wrap(String text, int maxW) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = line.length() == 0 ? word : line + " " + word;
			if (this.font.width(next) > maxW && line.length() > 0) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(next);
			}
			if (out.size() == 3) break;
		}
		if (line.length() > 0 && out.size() < 3) out.add(this.font.plainSubstrByWidth(line.toString(), maxW));
		return out;
	}
}
