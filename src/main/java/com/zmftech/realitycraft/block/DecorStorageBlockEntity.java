package com.zmftech.realitycraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.zmftech.realitycraft.content.RcContent;

/** Wardrobes, cupboards, refrigerators, stockings and stalls. */
public class DecorStorageBlockEntity extends BaseContainerBlockEntity {
	private NonNullList<ItemStack> items;

	public DecorStorageBlockEntity(BlockPos pos, BlockState state) {
		super(RcContent.STORAGE_ENTITY, pos, state);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
	}

	private int rows() {
		return getBlockState().getBlock() instanceof DecorBlock d ? Math.max(1, Math.min(6, d.spec().storage())) : 1;
	}

	@Override
	public int getContainerSize() {
		return rows() * 9;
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
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inv) {
		int r = rows();
		return new ChestMenu(r == 1 ? MenuType.GENERIC_9x1 : r == 2 ? MenuType.GENERIC_9x2 : MenuType.GENERIC_9x3, id, inv, this, Math.min(3, r));
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(in, items);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, items);
	}
}
