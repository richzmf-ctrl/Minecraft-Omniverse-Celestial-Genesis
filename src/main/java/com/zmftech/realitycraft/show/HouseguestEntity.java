package com.zmftech.realitycraft.show;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A computer-played contestant. The show decides where it goes; it walks there, sits down and looks at people by itself. */
public class HouseguestEntity extends PathfinderMob {
	private static final EntityDataAccessor<String> AVATAR = SynchedEntityData.defineId(HouseguestEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> GUEST = SynchedEntityData.defineId(HouseguestEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(HouseguestEntity.class, EntityDataSerializers.BOOLEAN);

	private HouseBuilder.Spot target;
	private int travel;
	/** Ticks until the houseguest wants to be somewhere else. */
	int restless;
	/** Moved directly by a running competition. */
	boolean puppet;

	public HouseguestEntity(EntityType<? extends HouseguestEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(AVATAR, "");
		b.define(GUEST, -1);
		b.define(SITTING, false);
	}

	public void setup(int guest, String avatar) {
		entityData.set(GUEST, guest);
		entityData.set(AVATAR, avatar);
	}

	public String avatar() {
		return entityData.get(AVATAR);
	}

	public int guest() {
		return entityData.get(GUEST);
	}

	public boolean sitting() {
		return entityData.get(SITTING);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 5f, .04f));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, HouseguestEntity.class, 4f, .03f));
	}

	HouseBuilder.Spot target() {
		return target;
	}

	/** Walks to a place. {@code now} skips the walk. */
	void go(HouseBuilder.Spot s, boolean now) {
		if (s == target && !now) return;
		stand();
		target = s;
		travel = 0;
		if (now) arrive();
	}

	private void stand() {
		if (sitting()) {
			entityData.set(SITTING, false);
			setNoGravity(false);
			if (target != null) snapTo(target.x() + target.stepX(), target.floor(), target.z() + target.stepZ(), getYRot(), 0);
		}
	}

	private void arrive() {
		getNavigation().stop();
		travel = -1;
		setDeltaMovement(Vec3.ZERO);
		snapTo(target.x(), target.sit() > 0 ? target.floor() + target.sit() - .6 : target.floor(), target.z(), target.yaw(), 0);
		turn(target.yaw());
		if (target.sit() > 0) {
			setNoGravity(true);
			entityData.set(SITTING, true);
		}
	}

	private void turn(float yaw) {
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	/** Places the houseguest for one tick of a competition. */
	void puppet(double x, double y, double z, float yaw) {
		stand();
		target = null;
		getNavigation().stop();
		setNoGravity(true);
		setDeltaMovement(Vec3.ZERO);
		setPos(x, y, z);
		turn(yaw);
		puppet = true;
	}

	void release() {
		if (!puppet) return;
		puppet = false;
		setNoGravity(false);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) return;
		if (sitting()) {
			setDeltaMovement(Vec3.ZERO);
			setYBodyRot(target == null ? getYRot() : target.yaw());
			return;
		}
		if (target == null || travel < 0 || puppet) return;
		double d = distanceToSqr(target.x(), target.floor(), target.z());
		if (d < 1.4 || ++travel > 240) arrive();
		else if (travel % 15 == 1 && !getNavigation().moveTo(target.x() + target.stepX(), target.floor(), target.z() + target.stepZ(), .95) && travel > 60) arrive();
	}

	@Override
	protected InteractionResult mobInteract(Player p, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (p instanceof ServerPlayer sp) {
			getLookControl().setLookAt(sp, 30, 30);
			ShowManager.get(sp.level().getServer()).talkTo(sp, guest());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource src, float amount) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}
}
