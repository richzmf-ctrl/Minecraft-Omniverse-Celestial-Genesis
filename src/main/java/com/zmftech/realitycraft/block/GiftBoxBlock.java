package com.zmftech.realitycraft.block;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.GiftInfo;
import com.zmftech.realitycraft.content.RcContent;

/** Open box: a nine-slot container. Wrapped: a sealed present that opens once and hands its contents over. */
public class GiftBoxBlock extends BaseEntityBlock {
	public static final BooleanProperty WRAPPED = BooleanProperty.create("wrapped");
	public static final IntegerProperty PAPER = IntegerProperty.create("paper", 0, 5), RIBBON = IntegerProperty.create("ribbon", 0, 5);
	private static final VoxelShape SHAPE = Block.box(1.5, 0, 1.5, 14.5, 12.4, 14.5);

	public GiftBoxBlock(BlockBehaviour.Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(DecorBlock.FACING, Direction.NORTH).setValue(WRAPPED, false).setValue(PAPER, 0).setValue(RIBBON, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(DecorBlock.FACING, WRAPPED, PAPER, RIBBON);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext c) {
		return defaultBlockState().setValue(DecorBlock.FACING, c.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
		return SHAPE;
	}

	@Override
	protected RenderShape getRenderShape(BlockState s) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
		return new GiftBoxBlockEntity(pos, s);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof GiftBoxBlockEntity g)) return InteractionResult.PASS;
		if (s.getValue(WRAPPED)) {
			if (player instanceof ServerPlayer sp) g.open(sp);
			return InteractionResult.SUCCESS;
		}
		if (player.isShiftKeyDown()) {
			if (level.isClientSide()) RealityCraft.screens.giftWrap(pos);
		} else if (!level.isClientSide()) player.openMenu(g);
		return InteractionResult.SUCCESS;
	}

	static ItemStack stackOf(BlockState s, GiftBoxBlockEntity g) {
		ItemStack stack = new ItemStack(RcContent.GIFT_BOX);
		if (!s.getValue(WRAPPED)) return stack;
		stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(WRAPPED, true).with(PAPER, s).with(RIBBON, s));
		stack.set(DataComponents.MAX_STACK_SIZE, 1);
		stack.set(RcContent.GIFT_INFO, g.info());
		stack.set(RcContent.GIFT_CONTENTS, g.contents());
		return stack;
	}

	@Override
	protected List<ItemStack> getDrops(BlockState s, LootParams.Builder b) {
		return b.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof GiftBoxBlockEntity g ? List.of(stackOf(s, g)) : List.of(new ItemStack(this));
	}

	/** Pick-block never copies the contents, only the empty box. */
	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState s, boolean data) {
		return new ItemStack(this);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
		// creative players do not get block drops, so a wrapped present would vanish with its contents: hand it over instead
		if (level instanceof ServerLevel sl && player.hasInfiniteMaterials() && s.getValue(WRAPPED) && level.getBlockEntity(pos) instanceof GiftBoxBlockEntity g) Block.popResource(sl, pos, stackOf(s, g));
		return super.playerWillDestroy(level, pos, s, player);
	}

	/** Item form: shows the gift card but never what is inside. */
	public static final class GiftItem extends BlockItem {
		public GiftItem(Block block, Item.Properties p) {
			super(block, p);
		}

		@Override
		public boolean canFitInsideContainerItems() {
			return false;
		}

		@Override
		public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
			super.appendHoverText(stack, ctx, display, out, flag);
			GiftInfo g = stack.get(RcContent.GIFT_INFO);
			if (g == null) return;
			if (!g.recipient().isEmpty()) out.accept(Component.translatable("gift.realitycraft.to", g.recipient()).withStyle(ChatFormatting.GOLD));
			if (!g.owner().isEmpty()) out.accept(Component.translatable("gift.realitycraft.from", g.owner()).withStyle(ChatFormatting.GRAY));
			if (!g.message().isEmpty()) out.accept(Component.literal(g.message()).withStyle(ChatFormatting.ITALIC));
			if (g.lock() > 0) out.accept(Component.translatable("gift.realitycraft.lock." + g.lock()).withStyle(ChatFormatting.RED));
		}
	}
}
