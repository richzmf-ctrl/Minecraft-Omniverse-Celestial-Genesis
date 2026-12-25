package com.zmftech.realitycraft.block;

import java.time.MonthDay;
import java.time.ZonedDateTime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.GiftInfo;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.GiftLock;

public class GiftBoxBlockEntity extends BaseContainerBlockEntity {
	private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
	private GiftInfo info = GiftInfo.EMPTY;

	public GiftBoxBlockEntity(BlockPos pos, BlockState state) {
		super(RcContent.GIFT_ENTITY, pos, state);
	}

	public GiftInfo info() {
		return info;
	}

	ItemContainerContents contents() {
		return ItemContainerContents.fromItems(items);
	}

	public boolean wrapped() {
		return getBlockState().getValue(GiftBoxBlock.WRAPPED);
	}

	/** Owner, named recipient (or anybody when no name is written) and operators. */
	public boolean mayHandle(Player p) {
		if (!wrapped() || !RealityCraft.SERVER.protectPresents || info.recipient().isEmpty()) return true;
		return info.ownerId().equals(p.getUUID().toString()) || info.recipient().equalsIgnoreCase(p.getGameProfile().name()) || RealityCraft.isOperator(p);
	}

	/** Seals the box. Everything is validated here because the request comes from a client. */
	public boolean wrap(ServerPlayer p, int paper, int ribbon, int lock, String recipient, String message) {
		if (wrapped() || !(level instanceof ServerLevel sl) || paper < 0 || paper > 5 || ribbon < 0 || ribbon > 5) return false;
		if (isEmpty()) {
			p.sendOverlayMessage(Component.translatable("message.realitycraft.gift_empty"));
			return false;
		}
		for (ItemStack s : items) if (!s.isEmpty() && !s.getItem().canFitInsideContainerItems()) {
			p.sendOverlayMessage(Component.translatable("message.realitycraft.gift_nested"));
			return false;
		}
		// close the box for anyone who still has it open, so items cannot be taken out after it is sealed
		for (ServerPlayer o : sl.players()) if (o.containerMenu instanceof DispenserMenu && o.containerMenu.slots.get(0).container == this) o.closeContainer();
		info = new GiftInfo(p.getGameProfile().name(), p.getUUID().toString(), GiftInfo.cleanName(recipient), GiftInfo.cleanMessage(message), GiftLock.byOrdinal(lock).ordinal());
		level.setBlock(worldPosition, getBlockState().setValue(GiftBoxBlock.WRAPPED, true).setValue(GiftBoxBlock.PAPER, paper).setValue(GiftBoxBlock.RIBBON, ribbon), Block.UPDATE_ALL);
		setChanged();
		level.playSound(null, worldPosition, RealityCraft.SOUND_WRAP, SoundSource.BLOCKS, .9f, 1f);
		return true;
	}

	/** Opens the present once: contents leave the box before anybody receives them, then the box is removed. */
	void open(ServerPlayer p) {
		if (!wrapped() || !(level instanceof ServerLevel sl) || isRemoved()) return;
		if (!mayHandle(p)) {
			p.sendOverlayMessage(Component.translatable("message.realitycraft.gift_not_yours", info.recipient()));
			return;
		}
		MonthDay eve = GiftLock.day(RealityCraft.SERVER.christmasEve, MonthDay.of(12, 24)), day = GiftLock.day(RealityCraft.SERVER.christmasDay, MonthDay.of(12, 25));
		if (!GiftLock.byOrdinal(info.lock()).canOpen(ZonedDateTime.now(GiftLock.zone(RealityCraft.SERVER.giftTimeZone)), eve, day)) {
			p.sendOverlayMessage(Component.translatable("message.realitycraft.gift_locked." + info.lock()));
			return;
		}
		NonNullList<ItemStack> out = items;
		items = NonNullList.withSize(9, ItemStack.EMPTY);
		setChanged();
		sl.removeBlock(worldPosition, false);
		for (ItemStack s : out) if (!s.isEmpty()) DecorBlock.give(p, s);
		sl.playSound(null, worldPosition, RealityCraft.SOUND_UNWRAP, SoundSource.BLOCKS, 1f, 1f);
		sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, worldPosition.getX() + .5, worldPosition.getY() + .6, worldPosition.getZ() + .5, 14, .35, .3, .35, .02);
		if (!info.message().isEmpty()) p.sendSystemMessage(Component.translatable("message.realitycraft.gift_card", info.owner(), info.message()));
	}

	/** A sealed present keeps its contents in the dropped item instead of spilling them. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (!state.getValue(GiftBoxBlock.WRAPPED)) super.preRemoveSideEffects(pos, state);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack s) {
		return !wrapped() && s.getItem().canFitInsideContainerItems();
	}

	@Override
	public boolean canTakeItem(net.minecraft.world.Container into, int slot, ItemStack s) {
		return !wrapped();
	}

	@Override
	public int getContainerSize() {
		return 9;
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> list) {
		items = list;
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.realitycraft.gift_box");
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inv) {
		return new DispenserMenu(id, inv, this);
	}

	@Override
	public boolean stillValid(Player p) {
		return !wrapped() && super.stillValid(p);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		items = NonNullList.withSize(9, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(in, items);
		info = in.read("gift", GiftInfo.CODEC).orElse(GiftInfo.EMPTY);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, items);
		out.store("gift", GiftInfo.CODEC, info);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter c) {
		super.applyImplicitComponents(c);
		GiftInfo g = c.get(RcContent.GIFT_INFO);
		if (g != null) info = g;
		ItemContainerContents in = c.get(RcContent.GIFT_CONTENTS);
		if (in != null) in.copyInto(items);
	}

	/** Clients learn the card, never the contents. */
	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider p) {
		CompoundTag t = saveCustomOnly(p);
		t.remove("Items");
		return t;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
