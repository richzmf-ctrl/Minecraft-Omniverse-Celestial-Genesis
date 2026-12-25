package com.zmftech.realitycraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.zmftech.realitycraft.content.RcContent;

/** One food item served on a plate. */
public class PlateBlockEntity extends BlockEntity {
	private ItemStack food = ItemStack.EMPTY;

	public PlateBlockEntity(BlockPos pos, BlockState state) {
		super(RcContent.PLATE_ENTITY, pos, state);
	}

	public ItemStack food() {
		return food;
	}

	public void setFood(ItemStack s) {
		food = s;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	public ItemStack take() {
		ItemStack s = food;
		setFood(ItemStack.EMPTY);
		return s;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !food.isEmpty()) Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .2, pos.getZ() + .5, take());
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		food = in.read("food", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		if (!food.isEmpty()) out.store("food", ItemStack.CODEC, food);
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
