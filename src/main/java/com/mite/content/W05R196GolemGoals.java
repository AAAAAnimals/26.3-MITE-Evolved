package com.mite.content;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.OfferFlowerGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** sd:13-16 and qc/qd/qh/qm. PathFinder parity remains a separately recorded adapter residual. */
public final class W05R196GolemGoals {
	private W05R196GolemGoals() {}

	public static void install(IronGolem golem, GoalSelector goals) {
		// Keep sd:11 qa(longMemory=true), sd:12 qe(.9,32), sd:17 px and sd:18 ql.
		goals.removeAllGoals(goal -> goal instanceof MoveBackToVillageGoal
				|| goal instanceof GolemRandomStrollInVillageGoal || goal instanceof OfferFlowerGoal);
		goals.addGoal(3, new ThroughVillage(golem));
		goals.addGoal(4, new TowardHome(golem));
		goals.addGoal(5, new Flower(golem));
		// Existing exact qm consumer: cactus short circuit,120 dice,10 x/y/z samples and speed cap.
		goals.addGoal(6, new MiteCactusPanicGoal(golem, 0.6));
	}

	/** rh.a(on,h,v,target):10-14 -> rh.c:24-79, non-intensive10-trial branch. */
	private static Vec3 toward(IronGolem golem, int horizontal, int vertical, double targetX, double targetZ) {
		int ox = Mth.floor(golem.getX()), oy = Mth.floor(golem.getY()), oz = Mth.floor(golem.getZ());
		double dx = targetX - golem.getX(), dz = targetZ - golem.getZ();
		double extendedRadius = golem.getHomeRadius() + horizontal;
		boolean restrict = golem.hasHome()
				&& homeDistanceSquared(golem, ox, oy, oz) + 4.0F < extendedRadius * extendedRadius;
		int bestX = ox, bestY = oy, bestZ = oz;
		float bestWeight = -100.0F;
		for (int attempt = 0; attempt < 10; attempt++) {
			int x = golem.getRandom().nextInt(2 * horizontal + 1) - horizontal;
			int y = golem.getRandom().nextInt(2 * vertical + 1) - vertical;
			int z = golem.getRandom().nextInt(2 * horizontal + 1) - horizontal;
			if (x * dx + z * dz >= 0.0) {
				x += ox; y += oy; z += oz;
				float radius = golem.getHomeRadius();
				if (!restrict || homeDistanceSquared(golem, x, y, z) < radius * radius) {
					float weight = golem.getWalkTargetValue(new BlockPos(x, y, z));
					if (weight > bestWeight) {
						bestWeight = weight;
						bestX = x; bestY = y; bestZ = z;
					}
				}
			}
		}
		return bestWeight > -100.0F ? new Vec3(bestX, bestY, bestZ) : null;
	}

	/** t.e and on.b:356-357 use float arithmetic, with strict home boundary. */
	private static float homeDistanceSquared(IronGolem golem, int x, int y, int z) {
		BlockPos home = golem.getHomePosition();
		float dx = home.getX() - x, dy = home.getY() - y, dz = home.getZ() - z;
		return dx * dx + dy * dy + dz * dz;
	}

	/** qc:20-105, speed.6, night only; visited doors persist and trim only one when size>15. */
	private static final class ThroughVillage extends Goal {
		private final IronGolem golem;
		private final List<MiteVillageRuntime.Door> visited = new ArrayList<>();
		private MiteVillageRuntime.Door door;
		private Path path;

		private ThroughVillage(IronGolem golem) {
			this.golem = golem;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override public boolean canUse() {
			if (visited.size() > 15) visited.remove(0);
			if (MiteMoon.isDaytime(golem.level()) || !(golem.level() instanceof ServerLevel level)) return false;
			int x = Mth.floor(golem.getX()), y = Mth.floor(golem.getY()), z = Mth.floor(golem.getZ());
			MiteVillageRuntime village = MiteVillageData.get(level).manager().nearestVillage(x, y, z, 0);
			if (village == null) return false;
			door = null;
			int best = Integer.MAX_VALUE;
			for (var candidate : village.doors()) {
				int distance = candidate.distanceSq(x, y, z);
				if (distance < best && !visited(candidate)) {
					door = candidate;
					best = distance;
				}
			}
			if (door == null) return false;
			path = doorPath(door.x, door.y, door.z);
			if (path != null) return true;
			Vec3 fallback = toward(golem, 10, 7, door.x, door.z);
			if (fallback == null) return false;
			path = doorPath(Mth.floor(fallback.x), (int) fallback.y, Mth.floor(fallback.z));
			return path != null;
		}

		private Path doorPath(int x, int y, int z) {
			var navigation = golem.getNavigation();
			boolean canOpen = navigation.getNodeEvaluator().canOpenDoors();
			navigation.setCanOpenDoors(false);
			try {
				return navigation.createPath(new BlockPos(x, y, z), 0,
						(int) golem.getAttributeValue(Attributes.FOLLOW_RANGE));
			} finally {
				navigation.setCanOpenDoors(canOpen);
			}
		}

		private boolean visited(MiteVillageRuntime.Door candidate) {
			for (var previous : visited) {
				if (candidate.x == previous.x && candidate.y == previous.y && candidate.z == previous.z) return true;
			}
			return false;
		}

		@Override public boolean canContinueToUse() {
			if (golem.getNavigation().isDone()) return false;
			float range = golem.getBbWidth() + 4.0F;
			return golem.distanceToSqr(door.x, door.y, door.z) > range * range;
		}
		@Override public void start() { golem.getNavigation().moveTo(path, 0.6); }
		@Override public void stop() {
			if (golem.getNavigation().isDone() || golem.distanceToSqr(door.x, door.y, door.z) < 16.0) visited.add(door);
		}
	}

	/** qd:15-39, outside canonical home restriction -> rh toward16/7, speed1. */
	private static final class TowardHome extends Goal {
		private final IronGolem golem;
		private Vec3 target;
		private TowardHome(IronGolem golem) { this.golem = golem; setFlags(EnumSet.of(Flag.MOVE)); }
		@Override public boolean canUse() {
			int x = Mth.floor(golem.getX()), y = Mth.floor(golem.getY()), z = Mth.floor(golem.getZ());
			float radius = golem.getHomeRadius();
			if (!golem.hasHome() || homeDistanceSquared(golem, x, y, z) < radius * radius) return false;
			BlockPos home = golem.getHomePosition();
			target = toward(golem, 16, 7, home.getX(), home.getZ());
			return target != null;
		}
		@Override public boolean canContinueToUse() { return !golem.getNavigation().isDone(); }
		@Override public void start() { golem.getNavigation().moveTo(target.x, target.y, target.z, 1.0); }
	}

	/** qh:12-45: day, nextInt8000, nearest ub only; raw400 tick counter with no gift transfer. */
	private static final class Flower extends Goal {
		private final IronGolem golem;
		private Villager villager;
		private int ticks;
		private Flower(IronGolem golem) { this.golem = golem; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
		@Override public boolean canUse() {
			if (!MiteMoon.isDaytime(golem.level())) return false;
			if (golem.getRandom().nextInt(8000) != 0) return false;
			villager = null;
			double closest = Double.MAX_VALUE;
			for (var candidate : golem.level().getEntitiesOfClass(Villager.class, golem.getBoundingBox().inflate(6.0, 2.0, 6.0))) {
				double distance = golem.distanceToSqr(candidate);
				if (distance <= closest) { villager = candidate; closest = distance; }
			}
			return villager != null;
		}
		@Override public boolean canContinueToUse() { return ticks > 0; }
		@Override public void start() { ticks = 400; golem.offerFlower(true); }
		@Override public void stop() { golem.offerFlower(false); villager = null; }
		@Override public boolean requiresUpdateEveryTick() { return true; }
		@Override public void tick() { golem.getLookControl().setLookAt(villager, 30.0F, 30.0F); ticks--; }
	}
}
