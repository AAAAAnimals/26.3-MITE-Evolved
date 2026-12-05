package com.mite.content;

import java.util.EnumSet;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** qm.a-c: R196 cactus-triggered escape, with the canonical 10x7 search range. */
public final class MiteCactusPanicGoal extends Goal {
	private final PathfinderMob mob;
	private final double speed;
	private double x, y, z;
	public MiteCactusPanicGoal(PathfinderMob mob, double speed) {
		this.mob = mob;
		double movementSpeed = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		this.speed = speed * movementSpeed > 0.3 ? 0.3 / movementSpeed : speed;
		setFlags(EnumSet.of(Flag.MOVE));
	}
	@Override public boolean canUse() {
		long last = ((MiteCactusContactState) mob).mite$lastCactusDamageTick();
		long elapsed = last < 1L ? -1L : mob.level().getGameTime() - last;
		boolean cactusPrompt = elapsed >= 0L && elapsed < 10L && mob.getNavigation().isDone();
		if (!cactusPrompt && mob.getRandom().nextInt(120) != 0) return false;
		Vec3 target = randomPosition();
		if (target == null) return false;
		if (mob instanceof net.minecraft.world.entity.npc.villager.Villager) {
			var path = mob.getNavigation().createPath(BlockPos.containing(target), 0, 16);
			if (path == null) return false;
			var end = path.getEndNode();
			if (end == null || MiteAiWorld.isInRain(mob.level(), end.x, end.y + 1, end.z)) return false;
		}
		x = target.x; y = target.y; z = target.z;
		return true;
	}
	@Override public boolean canContinueToUse() { return !mob.getNavigation().isDone(); }
	@Override public void start() { mob.getNavigation().moveTo(x, y, z, speed); }
	/** rh.c, non-intensive undirected branch: exactly 10 x/y/z draws, no modern position filters. */
	private Vec3 randomPosition() {
		int originX = Mth.floor(mob.getX()), originY = Mth.floor(mob.getY()), originZ = Mth.floor(mob.getZ());
		BlockPos origin = new BlockPos(originX, originY, originZ);
		double radius = (float) mob.getHomeRadius() + 10;
		boolean restrict = mob.hasHome() && homeDistanceSquared(origin) + 4.0F < radius * radius;
		float bestWeight = -100.0F;
		BlockPos best = origin;
		for (int attempt = 0; attempt < 10; attempt++) {
			int x = mob.getRandom().nextInt(21) - 10;
			int y = mob.getRandom().nextInt(15) - 7;
			int z = mob.getRandom().nextInt(21) - 10;
			BlockPos candidate = new BlockPos(originX + x, originY + y, originZ + z);
			float homeRadius = mob.getHomeRadius();
			if (!restrict || homeDistanceSquared(candidate) < homeRadius * homeRadius) {
				// qm:8-62 weighs rh candidates through rh.a(x,y,z) like every other rh caller; the villager
				// rain -1.0F lives inside W07R196GoalSupport.walkTargetWeight (W07R196GoalSupport.java:114-119),
				// not at this call site.
				float weight = W07R196GoalSupport.walkTargetWeight(mob,
						candidate.getX(), candidate.getY(), candidate.getZ());
				if (weight > bestWeight) {
					bestWeight = weight;
					best = candidate;
				}
			}
		}
		return bestWeight > -100.0F ? new Vec3(best.getX(), best.getY(), best.getZ()) : null;
	}
	/** t.e: integer subtraction then float multiplication/addition, not modern double distance. */
	private float homeDistanceSquared(BlockPos pos) {
		BlockPos home = mob.getHomePosition();
		float x = home.getX() - pos.getX(), y = home.getY() - pos.getY(), z = home.getZ() - pos.getZ();
		return x * x + y * y + z * z;
	}
}
