package com.zmftech.realitycraft.block;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.RcContent;

/** Every ordinary decoration and piece of furniture. Plain blocks: nothing here ticks and only storage uses a block entity. */
public class DecorBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final IntegerProperty SERVINGS = IntegerProperty.create("servings", 1, 6);

	protected final RcContent.Spec spec;
	private final Map<Direction, VoxelShape> shapes;

	public static DecorBlock create(RcContent.Spec s, BlockBehaviour.Properties p) {
		if (s.toggle()) return new Toggle(s, p);
		if (s.servings() > 0) return new Dish(s, p);
		if (s.storage() > 0 || s.use().equals("plate") || s.use().equals("portrait")) return new WithEntity(s, p);
		return new DecorBlock(s, p);
	}

	protected DecorBlock(RcContent.Spec spec, BlockBehaviour.Properties p) {
		super(p);
		this.spec = spec;
		double[] b = spec.shape();
		// flat decorations still need something to aim at
		double x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
		if (z1 - z0 < 1) z0 = Math.max(0, z1 - 1);
		if (y1 - y0 < .5) y1 = y0 + .5;
		if (x1 - x0 < 1) x1 = x0 + 1;
		shapes = Shapes.rotateHorizontal(Block.box(x0, y0, z0, x1, y1, z1));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	public RcContent.Spec spec() {
		return spec;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext c) {
		BlockState s = defaultBlockState();
		if (spec.place().equals("wall")) {
			if (c.getClickedFace().getAxis().isHorizontal()) {
				s = s.setValue(FACING, c.getClickedFace());
				if (canSurvive(s, c.getLevel(), c.getClickedPos())) return s;
			}
			for (Direction d : c.getNearestLookingDirections()) {
				if (!d.getAxis().isHorizontal()) continue;
				s = s.setValue(FACING, d.getOpposite());
				if (canSurvive(s, c.getLevel(), c.getClickedPos())) return s;
			}
			return null;
		}
		s = s.setValue(FACING, c.getHorizontalDirection().getOpposite());
		return canSurvive(s, c.getLevel(), c.getClickedPos()) ? s : null;
	}

	@Override
	protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
		return switch (spec.place()) {
		case "wall" -> {
			Direction back = s.getValue(FACING).getOpposite();
			BlockPos p = pos.relative(back);
			yield level.getBlockState(p).isFaceSturdy(level, p, back.getOpposite());
		}
		case "ceiling" -> !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
		default -> true;
		};
	}

	@Override
	protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos np, BlockState ns, RandomSource r) {
		return canSurvive(s, level, pos) ? s : Blocks.AIR.defaultBlockState();
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shapes.get(s.getValue(FACING));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (spec.sit() > 0) {
			if (player.isShiftKeyDown()) return InteractionResult.PASS;
			if (level instanceof ServerLevel sl) SeatEntity.sit(sl, pos, spec.sit(), s.getValue(FACING), player);
			return InteractionResult.SUCCESS;
		}
		return switch (spec.use()) {
		case "bells" -> sound(level, pos, RealityCraft.SOUND_BELLS);
		case "music" -> sound(level, pos, RealityCraft.SOUND_MUSIC_BOX);
		case "train" -> {
			puff(level, pos, 1.0, false);
			yield sound(level, pos, RealityCraft.SOUND_BELLS);
		}
		case "snow_globe" -> {
			puff(level, pos, .6, true);
			yield sound(level, pos, RealityCraft.SOUND_ORNAMENT);
		}
		case "shower" -> {
			if (level instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + .5, pos.getY() + 1.7, pos.getZ() + .5, 40, .2, .1, .2, 0);
				if (player.isOnFire()) player.clearFire();
			}
			yield sound(level, pos, SoundEvents.GENERIC_SPLASH);
		}
		case "wrap_station" -> {
			BlockPos box = nearbyBox(level, pos);
			if (box == null) {
				if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.translatable("message.realitycraft.station_needs_box"));
			} else if (level.isClientSide()) RealityCraft.screens.giftWrap(box);
			yield InteractionResult.SUCCESS;
		}
		case "advent" -> {
			if (player instanceof ServerPlayer sp) {
				java.time.LocalDate d = java.time.LocalDate.now(com.zmftech.realitycraft.core.GiftLock.zone(RealityCraft.SERVER.giftTimeZone));
				java.time.LocalDate x = java.time.LocalDate.of(d.getYear(), 12, 25);
				if (d.isAfter(x)) x = x.plusYears(1);
				long days = java.time.temporal.ChronoUnit.DAYS.between(d, x);
				sp.sendOverlayMessage(days == 0 ? Component.translatable("message.realitycraft.advent_today") : Component.translatable("message.realitycraft.advent", days));
			}
			yield InteractionResult.SUCCESS;
		}
		default -> InteractionResult.PASS;
		};
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		switch (spec.use()) {
		case "ornament_station" -> {
			var kind = RcContent.ORNAMENT_OF.get(stack.getItem());
			if (kind == null) break;
			if (!level.isClientSide()) {
				var all = com.zmftech.realitycraft.core.OrnamentKind.values();
				ItemStack next = new ItemStack(RcContent.ORNAMENTS.get(all[(kind.ordinal() + 1) % all.length]), stack.getCount());
				player.setItemInHand(hand, next);
				level.playSound(null, pos, RealityCraft.SOUND_ORNAMENT, SoundSource.BLOCKS, .7f, 1.1f);
			}
			return InteractionResult.SUCCESS;
		}
		case "sink" -> {
			if (stack.is(Items.BUCKET) || stack.is(Items.GLASS_BOTTLE)) {
				if (!level.isClientSide()) {
					ItemStack full = stack.is(Items.BUCKET) ? new ItemStack(Items.WATER_BUCKET) : net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER);
					stack.consume(1, player);
					give(player, full);
					level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1f, 1f);
				}
				return InteractionResult.SUCCESS;
			}
		}
		case "cocoa" -> {
			if (stack.is(Items.GLASS_BOTTLE)) {
				if (!level.isClientSide()) {
					stack.consume(1, player);
					give(player, new ItemStack(RcContent.ITEMS.get("hot_chocolate")));
					level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, .8f, 1f);
				}
				return InteractionResult.SUCCESS;
			}
		}
		default -> {
		}
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	static void give(Player p, ItemStack s) {
		if (!p.getInventory().add(s) && p.level() instanceof ServerLevel sl) net.minecraft.world.Containers.dropItemStack(sl, p.getX(), p.getY(), p.getZ(), s);
	}

	private static BlockPos nearbyBox(Level level, BlockPos pos) {
		BlockPos[] around = {pos.above(), pos.north(), pos.south(), pos.east(), pos.west()};
		for (BlockPos p : around) if (level.getBlockState(p).is(RcContent.GIFT_BOX)) return p;
		return null;
	}

	private static InteractionResult sound(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent s) {
		if (!level.isClientSide()) level.playSound(null, pos, s, SoundSource.BLOCKS, .9f, 1f);
		return InteractionResult.SUCCESS;
	}

	private static void puff(Level level, BlockPos pos, double y, boolean snow) {
		if (level instanceof ServerLevel sl) sl.sendParticles(snow ? ParticleTypes.SNOWFLAKE : ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + y, pos.getZ() + .5, snow ? 25 : 6, .15, .15, .15, .01);
	}

	protected boolean burning(BlockState s) {
		return true;
	}

	@Override
	public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
		double[] f = spec.flame();
		if (f == null || !burning(s)) return;
		boolean fire = spec.use().equals("fireplace");
		double x = f[0] / 16 - .5, z = f[2] / 16 - .5;
		double[] q = switch (s.getValue(FACING)) {
		case EAST -> new double[]{-z, x};
		case SOUTH -> new double[]{-x, -z};
		case WEST -> new double[]{z, -x};
		default -> new double[]{x, z};
		};
		double px = pos.getX() + .5 + q[0], py = pos.getY() + f[1] / 16, pz = pos.getZ() + .5 + q[1];
		if (fire) {
			if (r.nextInt(2) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, px + (r.nextDouble() - .5) * .4, py + r.nextDouble() * .2, pz + (r.nextDouble() - .5) * .15, 0, .02, 0);
			if (r.nextInt(5) == 0) level.playLocalSound(px, py, pz, RealityCraft.SOUND_FIREPLACE, SoundSource.BLOCKS, .5f + r.nextFloat() * .3f, .85f + r.nextFloat() * .3f, false);
		} else if (r.nextInt(6) == 0) level.addParticle(ParticleTypes.SMOKE, px, py, pz, 0, .002, 0);
	}

	/** Lamps, televisions, ovens and fireplaces: right-click switches them. */
	static final class Toggle extends DecorBlock {
		Toggle(RcContent.Spec s, BlockBehaviour.Properties p) {
			super(s, p);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, s.startOn()));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(FACING, LIT);
		}

		@Override
		protected boolean burning(BlockState s) {
			return s.getValue(LIT);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide()) {
				boolean on = !s.getValue(LIT);
				level.setBlock(pos, s.setValue(LIT, on), Block.UPDATE_ALL);
				if (spec.use().equals("fireplace")) level.playSound(null, pos, on ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .6f, 1f);
				else level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .4f, on ? 1f : .8f);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Placeable food that is eaten one serving at a time. */
	static final class Dish extends DecorBlock {
		Dish(RcContent.Spec s, BlockBehaviour.Properties p) {
			super(s, p);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SERVINGS, s.servings()));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(FACING, SERVINGS);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!player.canEat(false)) return InteractionResult.PASS;
			if (!level.isClientSide()) {
				player.getFoodData().eat(spec.nutrition(), spec.saturation());
				level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, .6f, 1f);
				int left = s.getValue(SERVINGS) - 1;
				if (left <= 0) level.removeBlock(pos, false);
				else level.setBlock(pos, s.setValue(SERVINGS, left), Block.UPDATE_ALL);
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		protected java.util.List<ItemStack> getDrops(BlockState s, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
			// a dish that has been started cannot be picked up again for a free refill
			return s.getValue(SERVINGS) == spec.servings() ? java.util.List.of(new ItemStack(this)) : java.util.List.of();
		}
	}

	/** Storage furniture and serving plates. */
	static final class WithEntity extends DecorBlock implements EntityBlock {
		WithEntity(RcContent.Spec s, BlockBehaviour.Properties p) {
			super(s, p);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
			if (spec.use().equals("portrait")) return new PortraitBlockEntity(pos, s);
			return spec.storage() > 0 ? new DecorStorageBlockEntity(pos, s) : new PlateBlockEntity(pos, s);
		}

		@Override
		protected InteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof PlateBlockEntity plate && plate.food().isEmpty() && stack.has(net.minecraft.core.component.DataComponents.FOOD)) {
				if (!level.isClientSide()) {
					plate.setFood(stack.copyWithCount(1));
					stack.consume(1, player);
				}
				return InteractionResult.SUCCESS;
			}
			return super.useItemOn(stack, s, level, pos, player, hand, hit);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			BlockEntity be = level.getBlockEntity(pos);
			if (be instanceof PlateBlockEntity plate) {
				if (plate.food().isEmpty()) return InteractionResult.PASS;
				if (!level.isClientSide()) give(player, plate.take());
				return InteractionResult.SUCCESS;
			}
			if (be instanceof PortraitBlockEntity f) {
				if (!level.isClientSide()) f.setSlot((f.slot() + 1) % com.zmftech.realitycraft.core.show.Season.MAX);
				return InteractionResult.SUCCESS;
			}
			if (be instanceof MenuProvider m) {
				if (!level.isClientSide()) {
					player.openMenu(m);
					level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, .35f, 1.2f);
				}
				return InteractionResult.SUCCESS;
			}
			return super.useWithoutItem(s, level, pos, player, hit);
		}
	}
}
