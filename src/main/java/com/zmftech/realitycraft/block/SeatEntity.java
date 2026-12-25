package com.zmftech.realitycraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.zmftech.realitycraft.content.RcContent;

/** Invisible seat. Exists only while somebody sits on it. */
public class SeatEntity extends Entity {
	public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	static void sit(ServerLevel level, BlockPos pos, double height, Direction facing, Player player) {
		if (player.isPassenger() || !level.getEntitiesOfClass(SeatEntity.class, new AABB(pos)).isEmpty()) return;
		SeatEntity s = new SeatEntity(RcContent.SEAT, level);
		s.snapTo(pos.getX() + .5 + facing.getStepX() * .08, pos.getY() + height, pos.getZ() + .5 + facing.getStepZ() * .08, facing.toYRot(), 0);
		level.addFreshEntity(s);
		player.startRiding(s, true, true);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && (getPassengers().isEmpty() && tickCount > 2 || !(level().getBlockState(blockPosition()).getBlock() instanceof DecorBlock))) discard();
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity e) {
		Direction d = Direction.fromYRot(getYRot());
		Vec3 front = new Vec3(getX() + d.getStepX() * .9, blockPosition().getY(), getZ() + d.getStepZ() * .9);
		AABB box = e.getBoundingBox().move(front.subtract(e.position()));
		return level().noCollision(e, box) ? front : new Vec3(getX(), blockPosition().getY() + 1.0, getZ());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource src, float amount) {
		return false;
	}
}
