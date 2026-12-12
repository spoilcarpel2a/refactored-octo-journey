package dev.ironpath.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Conversation with a gym NPC. Options are answered by the server. */
public class DialogScreen extends PanelScreen {
	private final int entityId;
	private final String text;
	private final List<String[]> options = new ArrayList<>();

	public DialogScreen(CompoundTag tag) {
		super(tag.getString("name"), 300, 96 + 22 * (tag.getList("options", Tag.TAG_STRING).size() / 2));
		entityId = tag.getInt("id");
		text = tag.getString("text");
		ListTag list = tag.getList("options", Tag.TAG_STRING);
		for (int i = 0; i + 1 < list.size(); i += 2) options.add(new String[] {list.getString(i), list.getString(i + 1)});
	}

	@Override
	protected void build() {
		int y = top + panelHeight - 6 - 22 * options.size();
		for (String[] option : options) {
			button(option[1], left + 20, y, panelWidth - 40, () -> {
				if (option[0].equals("bye")) {
					onClose();
					return;
				}
				CompoundTag tag = new CompoundTag();
				tag.putInt("id", entityId);
				tag.putString("opt", option[0]);
				send("npc", tag);
			});
			y += 22;
		}
	}

	@Override
	protected void draw(GuiGraphics g, int mouseX, int mouseY, float partial) {
		wrapped(g, text, left + 8, top + 22, panelWidth - 16, 0xFFFFFF);
	}
}
