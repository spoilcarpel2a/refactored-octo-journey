package dev.ironpath.client.gui;

import dev.ironpath.client.ClientState;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Meet registration, attempt declaration and the final results table. */
public final class MeetScreens {
	private static final String[] LIFT_NAMES = {"Squat", "Bench Press", "Deadlift"};
	private static final Exercise[] LIFTS = {Exercise.SQUAT, Exercise.BENCH_PRESS, Exercise.DEADLIFT};

	private MeetScreens() { }

	public static class Menu extends PanelScreen {
		private final long pos;
		private final int unlocked;

		public Menu(CompoundTag tag) {
			super("Powerlifting Meet", 300, 170);
			pos = tag.getLong("pos");
			unlocked = tag.getInt("tier");
		}

		@Override
		protected void build() {
			for (int i = 0; i < 4; i++) {
				int tier = i;
				button(i <= unlocked ? "Enter" : "Locked", left + 222, top + 58 + i * 24, 70, () -> {
					CompoundTag tag = new CompoundTag();
					tag.putLong("pos", pos);
					tag.putInt("tier", tier);
					send("meet_start", tag);
					onClose();
				}).active = i <= unlocked;
			}
		}

		@Override
		protected void draw(GuiGraphics g, int mouseX, int mouseY, float partial) {
			AthleteData d = ClientState.data;
			float total = 0;
			for (Exercise e : LIFTS) total += d.currentMax(e);
			g.drawString(font, "Your projected total: about " + Exercise.fmt(Math.round(total / 2.5f) * 2.5f) + " kg", left + 8, top + 24, 0xFFD24A);
			g.drawString(font, "Three attempts per lift. A podium qualifies you upward.", left + 8, top + 38, 0xC0C0C0);
			for (int i = 0; i < 4; i++) {
				g.drawString(font, AthleteData.TIER_NAMES[i], left + 8, top + 64 + i * 24, i <= unlocked ? 0xFFFFFF : 0x707070);
			}
		}
	}

	public static class Attempt extends PanelScreen {
		private final int tier, lift, attempt;
		private final float min, max;
		private final int[] results;
		private final float[] weights = new float[9];
		private float load;

		public Attempt(CompoundTag tag) {
			super(AthleteData.TIER_NAMES[Math.min(3, tag.getInt("tier"))], 300, 190);
			tier = tag.getInt("tier");
			lift = tag.getInt("lift");
			attempt = tag.getInt("attempt");
			min = tag.getFloat("min");
			max = tag.getFloat("max");
			load = tag.getFloat("suggested");
			int[] r = tag.getIntArray("results");
			results = r.length == 9 ? r : new int[9];
			int[] bits = tag.getIntArray("weights");
			for (int i = 0; i < Math.min(9, bits.length); i++) weights[i] = Float.intBitsToFloat(bits[i]);
		}

		@Override
		protected void build() {
			float[] deltas = {-20f, -5f, -2.5f, 2.5f, 5f, 20f};
			int x = left + 8;
			for (float delta : deltas) {
				button((delta > 0 ? "+" : "") + Exercise.fmt(delta), x, top + 134, 46, () -> load = Math.max(min, Math.min(500f, load + delta)));
				x += 48;
			}
			button("Load the bar", left + 8, top + 162, 140, () -> {
				CompoundTag tag = new CompoundTag();
				tag.putFloat("load", load);
				send("meet_attempt", tag);
				onClose();
			});
			button("Withdraw", left + 212, top + 162, 80, () -> {
				send("meet_cancel", new CompoundTag());
				onClose();
			});
		}

		@Override
		protected void draw(GuiGraphics g, int mouseX, int mouseY, float partial) {
			for (int l = 0; l < 3; l++) {
				int y = top + 24 + l * 14;
				g.drawString(font, LIFT_NAMES[l], left + 8, y, l == lift ? 0xFFD24A : 0xC0C0C0);
				for (int a = 0; a < 3; a++) {
					int i = l * 3 + a;
					String cell = results[i] == 0 ? (l == lift && a == attempt ? "now" : "-") : Exercise.fmt(weights[i]);
					int color = results[i] == 1 ? 0x60E060 : results[i] == 2 ? 0xE05050 : 0x808080;
					g.drawString(font, cell, left + 100 + a * 62, y, color);
				}
			}
			g.drawString(font, LIFT_NAMES[lift] + ", attempt " + (attempt + 1) + " of 3", left + 8, top + 76, 0xFFFFFF);
			g.drawString(font, "Your max today is about " + Exercise.fmt(Math.round(max / 2.5f) * 2.5f) + " kg", left + 8, top + 88, 0xC0C0C0);
			g.pose().pushPose();
			g.pose().translate(left + 8, top + 106, 0);
			g.pose().scale(2f, 2f, 1f);
			g.drawString(font, Exercise.fmt(load) + " kg", 0, 0, load > max * 1.03f ? 0xFF5050 : load > max * 0.95f ? 0xFFC040 : 0x80E080);
			g.pose().popPose();
			g.drawString(font, "minimum " + Exercise.fmt(min) + " kg", left + 150, top + 112, 0x808080);
		}

		@Override
		public boolean shouldCloseOnEsc() {
			return true;
		}
	}

	public static class Results extends PanelScreen {
		private final ListTag rows;
		private final int place;
		private final String note;

		public Results(CompoundTag tag) {
			super(AthleteData.TIER_NAMES[Math.min(3, tag.getInt("tier"))] + " - Results", 380, 190);
			rows = tag.getList("rows", Tag.TAG_COMPOUND);
			place = tag.getInt("place");
			note = tag.getString("note");
		}

		@Override
		protected void build() {
			button("Close", left + panelWidth - 66, top + panelHeight - 24, 60, this::onClose);
		}

		@Override
		protected void draw(GuiGraphics g, int mouseX, int mouseY, float partial) {
			int y = top + 22;
			int[] cols = {8, 28, 150, 190, 232, 274, 318, 352};
			String[] head = {"#", "Lifter", "kg", "Squat", "Bench", "Dead", "Total", "DOTS"};
			for (int i = 0; i < head.length; i++) g.drawString(font, head[i], left + cols[i], y, 0x9A9A9A);
			y += 12;
			for (int i = 0; i < rows.size(); i++) {
				CompoundTag r = rows.getCompound(i);
				boolean you = r.getBoolean("you");
				int color = you ? 0xFFD24A : 0xFFFFFF;
				if (you) g.fill(left + 4, y - 2, left + panelWidth - 4, y + 9, 0x40FFD24A);
				float total = r.getFloat("total");
				String[] cells = {total > 0 ? String.valueOf(i + 1) : "-", r.getString("name"), String.valueOf(Math.round(r.getFloat("mass"))),
						lift(r.getFloat("s")), lift(r.getFloat("b")), lift(r.getFloat("d")), total > 0 ? Exercise.fmt(total) : "DQ",
						total > 0 ? String.valueOf(Math.round(r.getFloat("dots"))) : "-"};
				for (int c = 0; c < cells.length; c++) g.drawString(font, cells[c], left + cols[c], y, color);
				y += 12;
			}
			String headline = place == 0 ? "No total" : place == 1 ? "1st place - gold" : place == 2 ? "2nd place - silver"
					: place == 3 ? "3rd place - bronze" : "Place " + place;
			g.drawString(font, headline, left + 8, top + panelHeight - 34, place >= 1 && place <= 3 ? 0x60E060 : 0xE0A030);
			g.drawString(font, font.plainSubstrByWidth(note, panelWidth - 84), left + 8, top + panelHeight - 20, 0xC0C0C0);
		}

		private static String lift(float kg) {
			return kg > 0 ? Exercise.fmt(kg) : "x";
		}
	}
}
