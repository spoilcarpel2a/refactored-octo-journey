package dev.ironpath.client.gui;

import java.util.List;

import dev.ironpath.block.StationBlock;
import dev.ironpath.client.ClientState;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.Muscle;
import dev.ironpath.core.StationType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Pick an exercise and load the bar before starting a set. */
public class StationScreen extends PanelScreen {
	private static final float[] PLATES = {25f, 20f, 15f, 10f, 5f, 2.5f, 1.25f};
	private final BlockPos pos;
	private final List<Exercise> exercises;
	private Exercise ex;
	private float load;

	public StationScreen(BlockPos pos) {
		super("Station", 330, 196);
		this.pos = pos;
		StationType type = Minecraft.getInstance().level.getBlockState(pos).getBlock() instanceof StationBlock sb ? sb.type : StationType.RACK;
		this.exercises = type.exercises();
		select(exercises.get(0));
	}

	private void select(Exercise e) {
		ex = e;
		AthleteData d = ClientState.data;
		float last = d.lastLoad[e.ordinal()];
		boolean used = last > 0 || d.bestE1rm[e.ordinal()] > 0;
		load = used ? e.clampLoad(last) : d.loadForFraction(e, 0.7f);
	}

	@Override
	protected void build() {
		int y = top + 24;
		for (Exercise e : exercises) {
			button(e.label, left + 8, y, 118, () -> {
				select(e);
				rebuildWidgets();
			}).active = e != ex;
			y += 22;
		}
		float step = ex.kind.step;
		float[] deltas = {-step * 8, -step * 2, -step, step, step * 2, step * 8};
		int x = left + 136;
		for (float delta : deltas) {
			String label = (delta > 0 ? "+" : "") + Exercise.fmt(delta);
			button(label, x, top + 122, 30, () -> load = ex.clampLoad(load + delta));
			x += 31;
		}
		button("Start set", left + 136, top + 168, 110, () -> {
			CompoundTag tag = new CompoundTag();
			tag.putLong("pos", pos.asLong());
			tag.putInt("ex", ex.ordinal());
			tag.putFloat("load", load);
			send("start_set", tag);
			onClose();
		});
		button("Leave", left + 250, top + 168, 72, this::onClose);
	}

	@Override
	protected void draw(GuiGraphics g, int mouseX, int mouseY, float partial) {
		AthleteData d = ClientState.data;
		int x = left + 136, y = top + 24;
		g.drawString(font, ex.label, x, y, 0xFFD24A);
		y = wrapped(g, ex.cue, x, y + 12, 186, 0xC0C0C0) + 4;
		StringBuilder muscles = new StringBuilder();
		for (Muscle m : Muscle.ALL) {
			float w = ex.weights[m.ordinal()];
			if (w >= 0.5f) muscles.append(muscles.length() > 0 ? ", " : "").append(m.label);
		}
		y = wrapped(g, "Trains: " + muscles, x, y, 186, 0x80C8FF) + 2;
		float max = d.currentMax(ex);
		float moved = d.movedLoad(ex, load);
		float fraction = moved / max;
		float shownMax = Math.max(0, max - d.bodyMass() * ex.bodyweightShare());
		g.drawString(font, "Estimated max: " + ex.describeLoad(Math.round(shownMax / ex.kind.step) * ex.kind.step), x, y, 0xFFFFFF);
		float sore = d.sorenessFor(ex);
		if (sore > 0.25f) g.drawString(font, "Sore: growth -" + Math.round(sore * 80) + "%", x, y + 10, 0xFF8060);

		g.drawString(font, ex.describeLoad(load), x, top + 100, 0xFFFFFF);
		int reps = AthleteData.repsPossible(fraction);
		String effort = Math.round(fraction * 100) + "% of max, " + (reps == 0 ? "too heavy" : "about " + reps + (reps == 1 ? " rep" : " reps"));
		g.drawString(font, effort, x, top + 111, fraction > 1.03f ? 0xFF5050 : fraction > 0.85f ? 0xFFC040 : 0x80E080);
		if (ex.kind == Exercise.LoadKind.BARBELL) {
			StringBuilder sb = new StringBuilder("Per side: ");
			float side = (load - 20f) / 2f;
			if (side <= 0) sb.append("empty bar");
			for (float plate : PLATES) {
				int n = 0;
				while (side >= plate - 0.001f) {
					side -= plate;
					n++;
				}
				if (n > 0) sb.append(n > 1 ? n + "x" : "").append(Exercise.fmt(plate)).append(' ');
			}
			g.drawString(font, sb.toString(), x, top + 147, 0xA0A0A0);
		}
		float fatigue = Minecraft.getInstance().level == null ? 0 : d.setFatigueAt(Minecraft.getInstance().level.getGameTime());
		if (fatigue > 0.03f) g.drawString(font, "Still recovering: " + Math.round((1 - fatigue) * 100) + "%", x, top + 157, 0xFFC040);
	}
}
