package com.mite.content;

import java.util.EnumSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/** Horse's player-only use of R196 px. */
public final class MiteR196WatchClosestGoal extends Goal {
	private static final float PROBABILITY = 0.02F;
	private static final double DISTANCE = 6.0D;

	private final Mob mob;
	private Entity target;
	private int lookTime;

	public MiteR196WatchClosestGoal(Mob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (this.mob.getRandom().nextFloat() >= PROBABILITY) return false;
		if (this.mob.getTarget() != null) this.target = this.mob.getTarget();
		this.target = this.mob.level().getNearestPlayer(
				this.mob.getX(), this.mob.getY(), this.mob.getZ(), DISTANCE, false);
		return this.target != null;
	}

	@Override
	public boolean canContinueToUse() {
		return this.target != null && this.target.isAlive()
				&& this.mob.distanceToSqr(this.target) <= DISTANCE * DISTANCE && this.lookTime > 0;
	}

	@Override
	public void start() {
		this.lookTime = 40 + this.mob.getRandom().nextInt(40);
	}

	@Override
	public void stop() {
		this.target = null;
	}

	@Override
	public void tick() {
		Entity target = this.target;
		if (target == null) return;
		this.mob.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(),
				10.0F, this.mob.getMaxHeadXRot());
		this.lookTime--;
	}
}
