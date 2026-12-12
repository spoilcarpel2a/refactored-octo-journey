package dev.ironpath.client.gui;

import java.util.List;

import dev.ironpath.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Dark panel centred on screen that all Iron Path menus share. */
public abstract class PanelScreen extends Screen {
	protected final int panelWidth, panelHeight;
	protected int left, top;

	protected PanelScreen(String title, int panelWidth, int panelHeight) {
		super(Component.literal(title));
		this.panelWidth = panelWidth;
		this.panelHeight = panelHeight;
	}

	@Override
	protected void init() {
		left = (width - panelWidth) / 2;
		top = Math.max(4, (height - panelHeight) / 2);
		build();
	}

	protected abstract void build();

	protected abstract void draw(GuiGraphics g, int mouseX, int mouseY, float partial);

	protected Button button(String label, int x, int y, int w, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		g.fill(0, 0, width, height, 0x70000000);
		g.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, 0xFF000000);
		g.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181A20);
		g.fill(left, top, left + panelWidth, top + 16, 0xFFB02828);
		g.drawString(font, title, left + 6, top + 4, 0xFFFFFF);
		draw(g, mouseX, mouseY, partial);
	}

	protected int wrapped(GuiGraphics g, String text, int x, int y, int maxWidth, int color) {
		List<FormattedCharSequence> lines = font.split(Component.literal(text), maxWidth);
		for (FormattedCharSequence line : lines) {
			g.drawString(font, line, x, y, color);
			y += 10;
		}
		return y;
	}

	protected void bar(GuiGraphics g, int x, int y, int w, float fraction, int color) {
		g.fill(x, y, x + w, y + 6, 0xFF2A2A30);
		g.fill(x, y, x + Math.round(w * Math.max(0f, Math.min(1f, fraction))), y + 6, color);
	}

	public static void send(String kind, CompoundTag tag) {
		ClientPlayNetworking.send(new Net.ToServer(kind, tag));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
