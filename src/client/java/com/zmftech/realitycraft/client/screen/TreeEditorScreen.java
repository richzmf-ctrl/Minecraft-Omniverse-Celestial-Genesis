package com.zmftech.realitycraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.zmftech.realitycraft.block.TreeBlock;
import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.client.TreePresets;
import com.zmftech.realitycraft.client.render.TreeRenderer;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;
import com.zmftech.realitycraft.net.RcNetwork;

/** Decoration editor. It leaves the world visible on the right, so every change is seen on the real tree. */
public class TreeEditorScreen extends RcScreen {
	private final BlockPos pos;
	private int tab, slot = -1, seen = -1;
	private EditBox name;
	private String status = "";

	public TreeEditorScreen(BlockPos pos) {
		super("tree_editor");
		this.pos = pos.immutable();
	}

	@Override
	protected String page() {
		return "";
	}

	private TreeBlockEntity tree() {
		return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof TreeBlockEntity t ? t : null;
	}

	private void send(RcNetwork.TreePayload p) {
		if (ClientPlayNetworking.canSend(RcNetwork.TreePayload.TYPE)) ClientPlayNetworking.send(p);
	}

	private void style(java.util.function.Consumer<TreeDecor> edit) {
		TreeBlockEntity t = tree();
		if (t == null) return;
		TreeDecor d = TreeDecor.decode(t.decor().encode(), t.size().points);
		if (d == null) return;
		edit.accept(d);
		d.ornaments.clear(); // the server keeps its own ornaments for style edits
		send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.STYLE, d.encode()));
	}

	@Override
	protected void init() {
		panelW = Math.min(width - 8, 214);
		panelH = height - 8;
		left = 4;
		top = 4;
		cx = left + 8;
		cw = panelW - 16;
		y = top + 28;
		build();
	}

	@Override
	protected void build() {
		TreeBlockEntity t = tree();
		if (t == null) return;
		seen = t.revision;
		String[] tabs = {"tab_designs", "tab_lights", "tab_ornaments"};
		int w = (cw - 8) / 3;
		for (int i = 0; i < 3; i++) {
			int n = i;
			button(tr(tabs[i]), cx + i * (w + 4), w, () -> {
				tab = n;
				status = "";
				rebuildWidgets();
			}).active = tab != i;
		}
		row();
		y += 4;
		TreeRenderer.selectedTree = null;
		TreeDecor d = t.decor();
		if (tab == 0) designs(t);
		else if (tab == 1) {
			slider("brightness", cx, cw, 0, 5, d.lights, true, v -> {
				if ((int) v != tree().decor().lights) style(q -> q.lights = (int) v);
			});
			row();
			cycle("light_color", cx, cw, TreeDecor.LightColor.values(), d.lightColor, v -> style(q -> q.lightColor = v));
			row();
			cycle("light_pattern", cx, cw, TreeDecor.LightPattern.values(), d.lightPattern, v -> style(q -> q.lightPattern = v));
			row();
			cycle("garland", cx, cw, TreeDecor.Garland.values(), d.garland, v -> style(q -> q.garland = v));
			row();
			cycle("ribbon", cx, cw, TreeDecor.Ribbon.values(), d.ribbon, v -> style(q -> q.ribbon = v));
			row();
			cycle("topper", cx, cw, TreeDecor.Topper.values(), d.topper, v -> style(q -> q.topper = v));
			row();
			cycle("skirt", cx, cw, TreeDecor.Skirt.values(), d.skirt, v -> style(q -> q.skirt = v));
		} else ornaments(d);
		addRenderableWidget(Button.builder(tr("done"), b -> onClose()).bounds(cx, top + panelH - 26, cw, 20).build());
	}

	private void designs(TreeBlockEntity t) {
		int i = 0;
		for (TreeDecor.Preset p : TreeDecor.Preset.values()) {
			button(Component.translatable("preset.realitycraft." + p.id()), i % 2 == 0 ? cx : second(), half(), () -> send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.PRESET, p.ordinal(), 0, 0, 0)));
			if (++i % 2 == 0) row();
		}
		if (i % 2 != 0) row();
		List<TreeShape.Size> sizes = new ArrayList<>();
		TreeBlock b = (TreeBlock) t.getBlockState().getBlock();
		for (TreeShape.Size s : TreeShape.Size.values()) if (b.allows(s)) sizes.add(s);
		if (sizes.size() > 1) {
			cycle("size", cx, cw, sizes, t.size(), s -> Component.literal(pretty(s)), s -> send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.RESIZE, s.ordinal(), 0, 0, 0)));
			row();
		}
		y += 12;
		name = addRenderableWidget(new EditBox(font, cx, y, cw - 64, 20, tr("preset_name")));
		name.setMaxLength(TreeDecor.MAX_NAME);
		button(tr("save"), cx + cw - 60, 60, () -> {
			status = tr(TreePresets.save(name.getValue(), tree().decor()) ? "preset_saved" : "preset_bad").getString();
			rebuildWidgets();
		});
		row();
		List<String> mine = List.copyOf(TreePresets.list());
		if (!mine.isEmpty() && y < top + panelH - 50) {
			String[] pick = {mine.get(0)};
			cycle("my_designs", cx, cw - 64, mine, mine.get(0), Component::literal, s -> pick[0] = s);
			button(tr("load"), cx + cw - 60, 60, () -> {
				TreeDecor d = TreePresets.load(pick[0], tree().size().points);
				if (d == null) status = tr("preset_unreadable").getString();
				else send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.DESIGN, d.encode()));
			});
		}
	}

	private void ornaments(TreeDecor d) {
		if (d.ornaments.isEmpty()) return;
		if (!d.ornaments.containsKey(slot)) slot = d.ornaments.firstKey();
		TreeRenderer.selectedTree = pos;
		TreeRenderer.selectedSlot = slot;
		TreeDecor.Ornament o = d.ornaments.get(slot);
		button(tr("previous"), cx, half(), () -> pick(d.ornaments.lowerEntry(slot), d.ornaments.lastEntry()));
		button(tr("next"), second(), half(), () -> pick(d.ornaments.higherEntry(slot), d.ornaments.firstEntry()));
		row();
		y += 14;
		slider("turn", cx, cw, 0, 15, o.turn(), true, v -> adjust((int) v, null, null));
		row();
		slider("lift", cx, cw, -4, 4, o.lift(), true, v -> adjust(null, (int) v, null));
		row();
		slider("ornament_size", cx, cw, 0, 4, o.scale(), true, v -> adjust(null, null, (int) v));
		row();
		button(tr("move"), cx, half(), () -> send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.MOVE, slot, 1, 0, 0)));
		button(tr("take_off"), second(), half(), () -> send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.REMOVE, slot, 0, 0, 0)));
	}

	private void pick(Map.Entry<Integer, TreeDecor.Ornament> next, Map.Entry<Integer, TreeDecor.Ornament> wrap) {
		slot = next != null ? next.getKey() : wrap.getKey();
		rebuildWidgets();
	}

	private void adjust(Integer turn, Integer lift, Integer scale) {
		TreeBlockEntity t = tree();
		TreeDecor.Ornament o = t == null ? null : t.decor().ornaments.get(slot);
		if (o == null) return;
		int a = turn == null ? o.turn() : turn, b = lift == null ? o.lift() : lift, c = scale == null ? o.scale() : scale;
		if (a != o.turn() || b != o.lift() || c != o.scale()) send(new RcNetwork.TreePayload(pos, RcNetwork.TreeAction.ADJUST, slot, a, b, c));
	}

	@Override
	public void tick() {
		super.tick();
		TreeBlockEntity t = tree();
		if (t == null) {
			onClose();
			return;
		}
		// another player (or the server) changed the tree: refresh, but never while a slider or text field is in use
		if (t.revision != seen && tab == 2 && !isDragging()) {
			seen = t.revision;
			if (!t.decor().ornaments.containsKey(slot)) rebuildWidgets();
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(left, top, left + panelW, top + panelH, 0xE614161B);
		g.fill(left, top, left + 2, top + panelH, RED);
		g.text(font, title, cx, top + 10, GOLD);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		TreeBlockEntity t = tree();
		if (t == null) return;
		String c = t.decor().ornaments.size() + " / " + t.size().points;
		g.text(font, c, left + panelW - 8 - font.width(c), top + 10, DIM);
		if (tab == 2) {
			TreeDecor.Ornament o = t.decor().ornaments.get(slot);
			if (o == null) g.textWithWordWrap(font, tr("no_ornaments"), cx, top + 60, cw, DIM);
			else g.text(font, Component.translatable("item.realitycraft." + o.kind().id()).append(o.name().isEmpty() ? "" : "  \"" + o.name() + "\""), cx, top + 81, TEXT);
		} else if (tab == 0 && !status.isEmpty()) g.text(font, status, cx, top + panelH - 38, GOLD);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		super.removed();
		TreeRenderer.selectedTree = null;
		TreeRenderer.selectedSlot = -1;
	}
}
