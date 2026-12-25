package com.zmftech.realitycraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.zmftech.realitycraft.content.RcContent;

/** A picture frame that shows one member of the running show's cast. */
public class PortraitBlockEntity extends BlockEntity {
	private int slot;

	public PortraitBlockEntity(BlockPos pos, BlockState state) {
		super(RcContent.PORTRAIT_ENTITY, pos, state);
	}

	public int slot() {
		return slot;
	}

	public void setSlot(int s) {
		slot = s;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		slot = Math.max(0, Math.min(63, in.getIntOr("slot", 0)));
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putInt("slot", slot);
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
