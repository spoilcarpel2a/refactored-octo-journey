package dev.ironpath.client.gui;

import dev.ironpath.client.ClientState;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.LiftSession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Heads-up display for a running set: bar position, stability, strength reserve and meet commands. */
public final class Hud {
	private static final String[] COMMANDS = {"", "START", "PRESS", "RACK", "DOWN"};

	private Hud() { }

	public static void render(GuiGraphics g, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) return;
		Font font = mc.font;
		int w = g.guiWidth(), h = g.guiHeight();
		ClientState.Session s = ClientState.local();
		if (ClientState.verdictTicks > 0) {
			int cx = w / 2, y = 112;
			for (int i = 0; i < 3; i++) {
				int x = cx - 34 + i * 26;
				g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF101010);
				g.fill(x, y, x + 16, y + 16, i < ClientState.verdictWhite ? 0xFFF4F4F4 : 0xFFD02020);
			}
			g.drawCenteredString(font, ClientState.verdictGood ? "GOOD LIFT" : "NO LIFT", cx, y + 22,
					ClientState.verdictGood ? 0x60FF60 : 0xFF5050);
		}
		if (s == null) {
			status(g, font, mc);
			return;
		}
		Exercise ex = s.ex;
		int cx = w / 2, base = 52;
		int left = cx - 120, right = cx + 120;
		g.fill(left - 4, base - 44, right + 4, base + 4, 0xA0101014);
		g.fill(left - 4, base - 44, right + 4, base - 43, 0xFFD03030);

		g.drawString(font, ex.label, left, base - 39, 0xFFFFFF);
		String load = ex.describeLoad(s.selected) + "  (" + Math.round(s.load / Math.max(1f, s.max) * 100f) + "% of max)";
		g.drawString(font, load, left, base - 28, 0xC8C8C8);
		String reps = s.meet ? "ATTEMPT" : s.reps + (s.reps == 1 ? " REP" : " REPS");
		g.pose().pushPose();
		g.pose().translate(right - font.width(reps) * 1.5f, base - 40, 0);
		g.pose().scale(1.5f, 1.5f, 1f);
		g.drawString(font, reps, 0, 0, 0xFFD24A);
		g.pose().popPose();

		// Stability: keep the marker inside the green zone with A and D.
		int barY = base - 15, half = 70;
		g.drawString(font, "STEADY", left, barY - 1, 0x9A9A9A);
		int bx = cx + 10;
		g.fill(bx - half, barY, bx + half, barY + 6, 0xFF2A2A30);
		g.fill(bx - half * 3 / 10, barY, bx + half * 3 / 10, barY + 6, 0xFF2E6B3A);
		float bal = Mth.lerp(partial, s.prevBalance, s.balance);
		int mx = bx + Math.round(bal * half);
		g.fill(mx - 2, barY - 2, mx + 2, barY + 8, Math.abs(bal) > 0.7f ? 0xFFFF4040 : Math.abs(bal) > 0.3f ? 0xFFFFC040 : 0xFFFFFFFF);

		// Strength reserve: how much is left before a rep fails.
		int ry = base - 5;
		g.drawString(font, "RESERVE", left, ry - 1, 0x9A9A9A);
		float margin = Mth.clamp(s.reserve / 12f, 0f, 1f);
		g.fill(bx - half, ry, bx + half, ry + 6, 0xFF2A2A30);
		int color = s.reserve < 1.5f ? 0xFFE03030 : s.reserve < 4f ? 0xFFE0A030 : 0xFF40B0E0;
		g.fill(bx - half, ry, bx - half + Math.round(2 * half * margin), ry + 6, color);
		String rir = s.reserve < 0.5f ? "limit" : "~" + Math.max(0, Math.round(s.reserve)) + " reps left";
		g.drawString(font, rir, bx + half + 4 - 0, ry - 1, 0xC8C8C8, false);

		// Range of motion gauge with the depth line.
		int gx = right + 44, gTop = base - 44, gH = 48;
		g.fill(gx - 1, gTop - 1, gx + 9, gTop + gH + 1, 0xA0101014);
		g.fill(gx, gTop, gx + 8, gTop + gH, 0xFF2A2A30);
		int depthY = gTop + gH - Math.round(LiftSession.DEPTH * gH) - 1;
		g.fill(gx - 2, depthY, gx + 10, depthY + 1, 0xFF50E070);
		g.fill(gx - 2, gTop + 1, gx + 10, gTop + 2, 0xFFFFD24A);
		int py = gTop + gH - Math.round(s.p(partial) * (gH - 4)) - 4;
		g.fill(gx - 3, py, gx + 11, py + 4, 0xFFFFFFFF);
		float speed = Math.abs(s.v) * 0.55f;
		g.drawString(font, String.format("%.2f m/s", speed), gx + 14, base - 30, 0xC8C8C8);
		g.drawString(font, "bar speed", gx + 14, base - 20, 0x808080);

		String jump = mc.options.keyJump.getTranslatedKeyMessage().getString();
		String back = mc.options.keyDown.getTranslatedKeyMessage().getString();
		String keys = "[" + jump + "] lift   [" + back + "] lower   ["
				+ mc.options.keyLeft.getTranslatedKeyMessage().getString() + "/"
				+ mc.options.keyRight.getTranslatedKeyMessage().getString() + "] steady   ["
				+ mc.options.keyShift.getTranslatedKeyMessage().getString() + "] " + (s.meet ? "rack" : "end set");
		g.drawCenteredString(font, keys, cx, base + 8, 0xB0B0B0);

		if (s.meet) {
			String cmd = s.command == LiftSession.CMD_START && ex == Exercise.SQUAT ? "SQUAT" : COMMANDS[Mth.clamp(s.command, 0, 4)];
			String text = cmd.isEmpty() ? "Wait for the command" : cmd + "!";
			g.pose().pushPose();
			g.pose().translate(cx, 80f, 0);
			g.pose().scale(cmd.isEmpty() ? 1.5f : 3f, cmd.isEmpty() ? 1.5f : 3f, 1f);
			g.drawCenteredString(font, text, 0, 0, cmd.isEmpty() ? 0xC0C0C0 : 0xFFE040);
			g.pose().popPose();
		}
	}

	private static void status(GuiGraphics g, Font font, Minecraft mc) {
		if (mc.level == null || mc.screen != null) return;
		AthleteData d = ClientState.data;
		long now = mc.level.getGameTime();
		int y = 4;
		float fatigue = d.setFatigueAt(now);
		if (fatigue > 0.02f) {
			int pct = Math.round((1f - fatigue) * 100f);
			g.fill(4, y, 96, y + 12, 0x90101014);
			g.fill(4, y + 11, 4 + Math.round(92 * (1f - fatigue)), y + 12, 0xFF40B0E0);
			g.drawString(font, "Recovered " + pct + "%", 7, y + 2, 0xFFFFFF);
			y += 14;
		}
		if (d.chalkUntil > now) {
			g.drawString(font, "Chalk " + time(d.chalkUntil - now), 7, y + 2, 0xE8E8E8);
			y += 11;
		}
		if (d.proteinUntil > now) {
			g.drawString(font, "Protein " + time(d.proteinUntil - now), 7, y + 2, 0xF0D090);
		}
	}

	private static String time(long ticks) {
		long s = ticks / 20;
		return s / 60 + ":" + String.format("%02d", s % 60);
	}
}
