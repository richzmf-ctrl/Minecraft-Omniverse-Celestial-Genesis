package com.zmftech.realitycraft.block;

import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.OrnamentKind;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;

/** Holds the one {@link TreeDecor} of a tree. All changes happen on the server and are then sent to nearby players. */
public class TreeBlockEntity extends BlockEntity {
	private TreeDecor decor = new TreeDecor();
	private String owner = "";
	/** Changes whenever the decorations do; lets the renderer reuse its cached mesh. */
	public int revision;

	public TreeBlockEntity(BlockPos pos, BlockState state) {
		super(RcContent.TREE_ENTITY, pos, state);
	}

	public TreeDecor decor() {
		return decor;
	}

	public TreeShape.Size size() {
		return TreeBlock.size(getBlockState());
	}

	public TreeShape.Variety variety() {
		return ((TreeBlock) getBlockState().getBlock()).variety;
	}

	void setOwner(UUID id) {
		if (owner.isEmpty()) owner = id.toString();
		setChanged();
	}

	public boolean mayDecorate(Player p) {
		if (level != null && level.dimension() == com.zmftech.realitycraft.show.ShowManager.SET && !p.hasInfiniteMaterials()) return false;
		return p.mayBuild() && (RealityCraft.SERVER.everyoneCanDecorate || owner.isEmpty() || owner.equals(p.getUUID().toString()) || RealityCraft.isOperator(p));
	}

	/** Saves, updates the emitted light and tells clients. */
	public void refresh() {
		revision++;
		setChanged();
		if (level == null || level.isClientSide()) return;
		BlockState s = getBlockState();
		if (s.getValue(TreeBlock.GLOW) != decor.blockLight()) level.setBlock(worldPosition, s.setValue(TreeBlock.GLOW, decor.blockLight()), Block.UPDATE_ALL);
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	private void sound(SoundEvent s, float pitch) {
		if (level != null) level.playSound(null, worldPosition, s, SoundSource.BLOCKS, .7f, pitch);
	}

	private int nearest(Vec3 at, java.util.function.IntPredicate allowed) {
		return TreeShape.nearest(size(), at.x - worldPosition.getX() - .5, at.y - worldPosition.getY(), at.z - worldPosition.getZ() - .5, allowed);
	}

	void useDecoration(ItemStack stack, Player player, Vec3 at) {
		if (!mayDecorate(player)) {
			player.sendOverlayMessage(Component.translatable("message.realitycraft.tree_protected"));
			return;
		}
		OrnamentKind k = RcContent.ORNAMENT_OF.get(stack.getItem());
		if (k != null) {
			int slot = nearest(at, i -> !decor.ornaments.containsKey(i));
			if (slot < 0) {
				player.sendOverlayMessage(Component.translatable("message.realitycraft.no_free_branch"));
				return;
			}
			hang(slot, k, stack);
			stack.consume(1, player);
			return;
		}
		if (applyAccessory(RcContent.ACCESSORIES.get(stack.getItem()))) {
			sound(RealityCraft.SOUND_ORNAMENT, .9f);
			refresh();
		}
	}

	private void hang(int slot, OrnamentKind k, ItemStack stack) {
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		decor.ornaments.put(slot, new TreeDecor.Ornament(k, 0, 0, 2, name == null ? "" : TreeDecor.cleanName(name.getString())));
		sound(RealityCraft.SOUND_ORNAMENT, .95f + .1f * (slot % 3));
		refresh();
	}

	private boolean applyAccessory(String id) {
		switch (id) {
		case "tree_lights_warm" -> lights(TreeDecor.LightColor.WARM_WHITE);
		case "tree_lights_multicolor" -> lights(TreeDecor.LightColor.MULTICOLOR);
		case "tree_lights_cool" -> lights(TreeDecor.LightColor.COOL_WHITE);
		case "garland_gold_beads" -> decor.garland = TreeDecor.Garland.GOLD_BEADS;
		case "garland_red_beads" -> decor.garland = TreeDecor.Garland.RED_BEADS;
		case "garland_silver_tinsel" -> decor.garland = TreeDecor.Garland.SILVER_TINSEL;
		case "garland_popcorn" -> decor.garland = TreeDecor.Garland.POPCORN;
		case "tree_ribbon_red" -> decor.ribbon = TreeDecor.Ribbon.RED;
		case "tree_ribbon_gold" -> decor.ribbon = TreeDecor.Ribbon.GOLD;
		case "tree_ribbon_plaid" -> decor.ribbon = TreeDecor.Ribbon.PLAID;
		case "topper_gold_star" -> decor.topper = TreeDecor.Topper.GOLD_STAR;
		case "topper_silver_star" -> decor.topper = TreeDecor.Topper.SILVER_STAR;
		case "topper_lit_star" -> decor.topper = TreeDecor.Topper.LIT_STAR;
		case "topper_angel" -> decor.topper = TreeDecor.Topper.ANGEL;
		case "tree_skirt_red_velvet" -> decor.skirt = TreeDecor.Skirt.RED_VELVET;
		case "tree_skirt_white_fur" -> decor.skirt = TreeDecor.Skirt.WHITE_FUR;
		case "tree_skirt_plaid" -> decor.skirt = TreeDecor.Skirt.PLAID;
		default -> {
			return false;
		}
		}
		return true;
	}

	private void lights(TreeDecor.LightColor c) {
		decor.lightColor = c;
		if (decor.lights == 0) decor.lights = 4;
	}

	void removeNear(Player player, Vec3 at) {
		if (!mayDecorate(player)) return;
		int slot = nearest(at, decor.ornaments::containsKey);
		if (slot >= 0) remove(slot, player);
	}

	private void remove(int slot, Player player) {
		TreeDecor.Ornament o = decor.ornaments.remove(slot);
		if (o == null) return;
		if (!player.hasInfiniteMaterials()) DecorBlock.give(player, stackOf(o));
		sound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1.2f);
		refresh();
	}

	private static ItemStack stackOf(TreeDecor.Ornament o) {
		ItemStack s = new ItemStack(RcContent.ORNAMENTS.get(o.kind()));
		if (!o.name().isEmpty()) s.set(DataComponents.CUSTOM_NAME, Component.literal(o.name()));
		return s;
	}

	/** Replaces the lights, garland, ribbon, topper and skirt but keeps the ornaments. */
	public void setStyle(TreeDecor d) {
		TreeDecor n = TreeDecor.decode(d.encode(), size().points);
		if (n == null) return;
		n.ornaments.clear();
		n.ornaments.putAll(decor.ornaments);
		decor = n;
		refresh();
	}

	/** Decorates a tree that belongs to a built set. */
	public void stage(TreeDecor d) {
		decor = d;
		refresh();
	}

	/** Turns, moves up or down, or resizes one ornament. */
	public void adjust(int slot, int turn, int lift, int scale) {
		TreeDecor.Ornament o = decor.ornaments.get(slot);
		if (o == null || turn < 0 || turn > 15 || lift < -4 || lift > 4 || scale < 0 || scale > 4) return;
		decor.ornaments.put(slot, new TreeDecor.Ornament(o.kind(), turn, lift, scale, o.name()));
		refresh();
	}

	public void removeSlot(int slot, Player p) {
		remove(slot, p);
	}

	/** Moves an ornament to the next free attachment point. */
	public void moveSlot(int slot, int step) {
		TreeDecor.Ornament o = decor.ornaments.get(slot);
		if (o == null) return;
		int n = size().points;
		for (int i = 1; i < n; i++) {
			int to = Math.floorMod(slot + i * (step < 0 ? -1 : 1), n);
			if (decor.ornaments.containsKey(to)) continue;
			decor.ornaments.remove(slot);
			decor.ornaments.put(to, o);
			refresh();
			return;
		}
	}

	/**
	 * Applies a complete design. In creative it is free. In survival every ornament comes out of the player's inventory (plus the ones
	 * already on the tree), and whatever is not needed is handed back, so nothing is ever created or lost.
	 *
	 * @return number of ornaments in the design that the player did not have
	 */
	public int applyDesign(TreeDecor design, Player player) {
		boolean free = player.hasInfiniteMaterials();
		int missing = 0;
		if (!free) {
			for (TreeDecor.Ornament o : decor.ornaments.values()) DecorBlock.give(player, stackOf(o));
			decor.ornaments.clear();
		}
		TreeDecor n = TreeDecor.decode(design.encode(), size().points);
		if (n == null) return -1;
		for (Map.Entry<Integer, TreeDecor.Ornament> e : Map.copyOf(n.ornaments).entrySet()) {
			if (free || takeOne(player, RcContent.ORNAMENTS.get(e.getValue().kind()))) continue;
			n.ornaments.remove(e.getKey());
			missing++;
		}
		decor = n;
		sound(RealityCraft.SOUND_BELLS, 1f);
		refresh();
		return missing;
	}

	private static boolean takeOne(Player p, Item it) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && s.getItem() == it) {
				inv.removeItem(i, 1);
				return true;
			}
		}
		return false;
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		TreeDecor d = TreeDecor.decode(in.getStringOr("decor", ""), size().points);
		decor = d == null ? new TreeDecor() : d;
		owner = in.getStringOr("owner", "");
		revision++;
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putString("decor", decor.encode());
		out.putString("owner", owner);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter c) {
		super.applyImplicitComponents(c);
		String s = c.get(RcContent.TREE_DECOR);
		TreeDecor d = s == null ? null : TreeDecor.decode(s, size().points);
		if (d != null) decor = d;
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder b) {
		super.collectImplicitComponents(b);
		b.set(RcContent.TREE_DECOR, decor.encode());
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider p) {
		return saveCustomOnly(p);
	}
}
