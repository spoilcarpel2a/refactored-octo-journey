package dev.ironpath.client.gui;

import dev.ironpath.client.ClientState;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.Muscle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Training log: muscle levels, soreness, lift records and competition standing. */
public class LogScreen extends PanelScreen {
	public LogScreen() {
		super("Training Log", 410, 236);
	}

	@Override
	protected void build() {
		button("Close", left + 100, top + panelHeight - 24, 60, this::onClose);
	}

	@Override
	protected void draw(GuiGraphics g, int mouseX, int mouseY, float partial) {
		AthleteData d = ClientState.data;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 6, top + 20, left + 86, top + 124, 40, 0.0625f,
					mouseX, mouseY, mc.player);
		}
		g.drawString(font, Math.round(d.bodyMass()) + " kg", left + 8, top + 140, 0xFFFFFF);
		float total = d.total();
		g.drawString(font, "Gym total: " + Exercise.fmt(total) + " kg", left + 8, top + 152, 0xFFD24A);
		g.drawString(font, "Meet best: " + Exercise.fmt(d.bestTotal) + " kg", left + 8, top + 164, 0xC0C0C0);
		g.drawString(font, "DOTS: " + Math.round(AthleteData.dots(d.bestTotal, d.bodyMass())), left + 8, top + 176, 0xC0C0C0);
		g.drawString(font, "Medals: " + d.medals + (d.champion ? "  World Champion" : ""), left + 8, top + 188, 0xC0C0C0);
		g.drawString(font, "Next: " + AthleteData.TIER_NAMES[Math.min(3, d.tier)], left + 8, top + 200, 0x80C8FF);
		g.drawString(font, d.totalReps + " reps logged", left + 8, top + 212, 0x808080);

		int x = left + 100, y = top + 22;
		g.drawString(font, "MUSCLES", x, y, 0x9A9A9A);
		g.drawString(font, "sore", x + 118, y, 0x9A9A9A);
		y += 11;
		for (Muscle m : Muscle.ALL) {
			float level = d.level(m);
			g.drawString(font, m.label, x, y, 0xFFFFFF);
			g.drawString(font, String.valueOf((int) level), x + 62, y, 0xFFD24A);
			bar(g, x + 78, y + 1, 36, level - (int) level, 0xFF40B0E0);
			float sore = d.soreness[m.ordinal()];
			bar(g, x + 118, y + 1, 24, sore, sore > 0.5f ? 0xFFE04040 : 0xFFE0A030);
			y += 11;
		}
		int px = x;
		y += 4;
		long day = mc.level == null ? -2 : mc.level.getDayTime() / 24000L;
		if (d.hasProgram(day)) {
			g.drawString(font, "TODAY'S PROGRAM", px, y, 0x9A9A9A);
			y += 11;
			for (int k = 0; k < 3; k++) {
				boolean done = d.programDone[k] >= d.programSets[k];
				String line = Exercise.ALL[d.programExercise[k]].label + " " + d.programSets[k] + "x" + d.programReps[k] + "  "
						+ d.programDone[k] + "/" + d.programSets[k];
				g.drawString(font, line, px, y, done ? 0x60E060 : 0xFFFFFF);
				y += 10;
			}
		} else {
			wrapped(g, "Ask Coach Viktor for a program.", px, y, 140, 0x808080);
		}

		x = left + 254;
		y = top + 22;
		g.drawString(font, "LIFT", x, y, 0x9A9A9A);
		g.drawString(font, "max", x + 96, y, 0x9A9A9A);
		g.drawString(font, "best", x + 124, y, 0x9A9A9A);
		y += 11;
		for (Exercise e : Exercise.ALL) {
			String name = e.label.length() > 17 ? e.label.substring(0, 16) + "." : e.label;
			g.drawString(font, name, x, y, e.competition ? 0xFFD24A : 0xFFFFFF);
			float max = Math.max(0, d.freshMax(e) - d.bodyMass() * e.bodyweightShare());
			g.drawString(font, Exercise.fmt(Math.round(max / e.kind.step) * e.kind.step), x + 96, y, 0xC0C0C0);
			boolean done = d.bestE1rm[e.ordinal()] > 0;
			g.drawString(font, done ? Exercise.fmt(d.bestSingle[e.ordinal()]) : "-", x + 124, y, done ? 0x80E080 : 0x606060);
			y += 10;
		}
	}
}
