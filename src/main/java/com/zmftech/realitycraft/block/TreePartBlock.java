package com.zmftech.realitycraft.block;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.TreeShape;

/** Invisible cell of a tree. Its state holds the offset to the trunk, so it needs no block entity. */
public class TreePartBlock extends Block {
	static final IntegerProperty X = IntegerProperty.create("dx", 0, 6), Y = IntegerProperty.create("dy", 0, 7), Z = IntegerProperty.create("dz", 0, 6);
	private static final Map<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();

	public TreePartBlock(BlockBehaviour.Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(X, 3).setValue(Y, 0).setValue(Z, 3));
	}

	static BlockState state(int[] c) {
		return RcContent.TREE_PART.defaultBlockState().setValue(X, c[0] + 3).setValue(Y, c[1]).setValue(Z, c[2] + 3);
	}

	public static BlockPos base(BlockPos p, BlockState s) {
		return p.offset(3 - s.getValue(X), -s.getValue(Y), 3 - s.getValue(Z));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(X, Y, Z);
	}

	@Override
	protected RenderShape getRenderShape(BlockState s) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState s) {
		return true;
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
		BlockState b = level.getBlockState(base(pos, s));
		if (!(b.getBlock() instanceof TreeBlock)) return Shapes.empty();
		TreeShape.Size size = TreeBlock.size(b);
		int key = size.ordinal() * 1000 + s.getValue(X) * 100 + s.getValue(Y) * 10 + s.getValue(Z);
		return SHAPES.computeIfAbsent(key, k -> TreeBlock.cellShape(size, s.getValue(X) - 3, s.getValue(Y), s.getValue(Z) - 3));
	}

	/** Only the inner half of the cone is solid, so players can stand close and reach the branches. */
	@Override
	protected VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
		return s.getValue(X) == 3 && s.getValue(Z) == 3 ? Shapes.box(.3, 0, .3, .7, 1, .7) : Shapes.empty();
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
		BlockPos b = base(pos, s);
		if (!level.isClientSide() && level.getBlockState(b).getBlock() instanceof TreeBlock) level.destroyBlock(b, !player.hasInfiniteMaterials(), player, 512);
		return super.playerWillDestroy(level, pos, s, player);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(s, level, pos, moved);
		BlockPos b = base(pos, s);
		BlockState bs = level.getBlockState(b);
		// removed by something other than a resize: the whole tree comes down with it
		if (bs.getBlock() instanceof TreeBlock) {
			int[] rel = {pos.getX() - b.getX(), pos.getY() - b.getY(), pos.getZ() - b.getZ()};
			for (int[] c : TreeShape.cells(TreeBlock.size(bs))) if (java.util.Arrays.equals(c, rel)) {
				level.destroyBlock(b, true, null, 512);
				return;
			}
		}
	}

	@Override
	protected List<ItemStack> getDrops(BlockState s, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
		return List.of();
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState s, boolean data) {
		BlockPos b = base(pos, s);
		return level.getBlockState(b).getBlock() instanceof TreeBlock t ? t.getCloneItemStack(level, b, level.getBlockState(b), data) : ItemStack.EMPTY;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return TreeBlock.useItem(stack, level, base(pos, s), player, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return TreeBlock.useEmpty(level, base(pos, s), player, hit);
	}
}
