package com.zmftech.realitycraft.block;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;

/** Trunk block of a Christmas tree. It owns the decorations; {@link TreePartBlock} cells around it make the whole tree clickable. */
public class TreeBlock extends BaseEntityBlock {
	/** Index into {@link TreeShape.Size}. */
	public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 4);
	public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 14);
	private static final VoxelShape[] SHAPES = new VoxelShape[5];
	public final TreeShape.Variety variety;

	public TreeBlock(TreeShape.Variety variety, BlockBehaviour.Properties p) {
		super(p);
		this.variety = variety;
		registerDefaultState(stateDefinition.any().setValue(SIZE, defaultSize().ordinal()).setValue(GLOW, 0));
	}

	private TreeShape.Size defaultSize() {
		return variety == TreeShape.Variety.TABLETOP ? TreeShape.Size.TABLETOP : variety == TreeShape.Variety.PUBLIC ? TreeShape.Size.EXTRA_LARGE : TreeShape.Size.MEDIUM;
	}

	/** Which sizes this tree comes in. */
	public boolean allows(TreeShape.Size s) {
		return switch (variety) {
		case TABLETOP -> s == TreeShape.Size.TABLETOP;
		case PUBLIC -> s == TreeShape.Size.LARGE || s == TreeShape.Size.EXTRA_LARGE;
		default -> s != TreeShape.Size.TABLETOP;
		};
	}

	public static TreeShape.Size size(BlockState s) {
		return TreeShape.Size.values()[s.getValue(SIZE)];
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(SIZE, GLOW);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
		return new TreeBlockEntity(pos, s);
	}

	@Override
	protected RenderShape getRenderShape(BlockState s) {
		return RenderShape.INVISIBLE;
	}

	static VoxelShape cellShape(TreeShape.Size s, int x, int y, int z) {
		VoxelShape v = Shapes.empty();
		for (float[] b : TreeShape.boxes(s, x, y, z)) v = Shapes.or(v, Shapes.box(b[0], b[1], b[2], b[3], Math.min(1, Math.max(b[4], b[1] + .02)), b[5]));
		return v;
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
		int i = s.getValue(SIZE);
		if (SHAPES[i] == null) SHAPES[i] = cellShape(TreeShape.Size.values()[i], 0, 0, 0);
		return SHAPES[i];
	}

	static boolean fits(Level level, BlockPos base, TreeShape.Size size) {
		for (int[] c : TreeShape.cells(size)) {
			BlockPos p = base.offset(c[0], c[1], c[2]);
			if (level.isOutsideBuildHeight(p)) return false;
			BlockState s = level.getBlockState(p);
			if (s.is(RcContent.TREE_PART)) {
				if (!base.equals(TreePartBlock.base(p, s))) return false;
			} else if (!s.canBeReplaced() || !s.getFluidState().isEmpty()) return false;
		}
		return true;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext c) {
		// the largest allowed size that fits; the decoration editor can change it later
		TreeShape.Size want = defaultSize();
		BlockItemStateProperties st = c.getItemInHand().get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
		if (st != null && st.get(SIZE) != null) want = TreeShape.Size.values()[st.get(SIZE)];
		return fits(c.getLevel(), c.getClickedPos(), want) ? defaultBlockState().setValue(SIZE, want.ordinal()) : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, s, placer, stack);
		if (level.isClientSide()) return;
		fill(level, pos, size(s));
		if (level.getBlockEntity(pos) instanceof TreeBlockEntity t) {
			if (placer != null) t.setOwner(placer.getUUID());
			t.refresh();
		}
	}

	static void fill(Level level, BlockPos base, TreeShape.Size size) {
		for (int[] c : TreeShape.cells(size)) level.setBlock(base.offset(c[0], c[1], c[2]), TreePartBlock.state(c), Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
	}

	static void clear(Level level, BlockPos base, TreeShape.Size size) {
		for (int[] c : TreeShape.cells(size)) {
			BlockPos p = base.offset(c[0], c[1], c[2]);
			BlockState s = level.getBlockState(p);
			if (s.is(RcContent.TREE_PART) && base.equals(TreePartBlock.base(p, s))) level.removeBlock(p, false);
		}
	}

	/** Changes the size when there is room and no ornament would lose its place. */
	public static boolean resize(ServerLevel level, BlockPos base, TreeShape.Size to) {
		BlockState s = level.getBlockState(base);
		if (!(s.getBlock() instanceof TreeBlock b) || !b.allows(to) || size(s) == to || !fits(level, base, to)) return false;
		if (!(level.getBlockEntity(base) instanceof TreeBlockEntity t) || !t.decor().ornaments.isEmpty() && t.decor().ornaments.lastKey() >= to.points) return false;
		TreeShape.Size from = size(s);
		level.setBlock(base, s.setValue(SIZE, to.ordinal()), Block.UPDATE_ALL);
		clear(level, base, from);
		fill(level, base, to);
		t.refresh();
		return true;
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(s, level, pos, moved);
		if (!(level.getBlockState(pos).getBlock() instanceof TreeBlock)) clear(level, pos, size(s));
	}

	@Override
	protected List<ItemStack> getDrops(BlockState s, LootParams.Builder b) {
		ItemStack stack = new ItemStack(this);
		if (b.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof TreeBlockEntity t) write(stack, s, t);
		return List.of(stack);
	}

	private static void write(ItemStack stack, BlockState s, TreeBlockEntity t) {
		boolean plain = t.decor().encode().equals(new TreeDecor().encode());
		if (!plain) stack.set(RcContent.TREE_DECOR, t.decor().encode());
		if (!plain || size(s) != ((TreeBlock) s.getBlock()).defaultSize()) stack.set(net.minecraft.core.component.DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(SIZE, s));
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState s, boolean data) {
		ItemStack stack = new ItemStack(this);
		if (data && level.getBlockEntity(pos) instanceof TreeBlockEntity t) write(stack, s, t);
		return stack;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return useItem(stack, level, pos, player, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return useEmpty(level, pos, player, hit);
	}

	static InteractionResult useItem(ItemStack stack, Level level, BlockPos base, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(base) instanceof TreeBlockEntity t)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!RcContent.ORNAMENT_OF.containsKey(stack.getItem()) && !RcContent.ACCESSORIES.containsKey(stack.getItem())) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel) t.useDecoration(stack, player, hit.getLocation());
		return InteractionResult.SUCCESS;
	}

	static InteractionResult useEmpty(Level level, BlockPos base, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(base) instanceof TreeBlockEntity t)) return InteractionResult.PASS;
		if (!player.isShiftKeyDown()) {
			if (level.isClientSide()) RealityCraft.screens.treeEditor(base);
		} else if (!level.isClientSide()) t.removeNear(player, hit.getLocation());
		return InteractionResult.SUCCESS;
	}
}
