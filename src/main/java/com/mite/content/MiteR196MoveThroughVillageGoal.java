package com.mite.content;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * R196 {@code qc}（EntityAIMoveThroughVillage）逐行移植，canonical {@code qc.java:1-107}。
 * 村庄/门载体 = {@link MiteVillageManager#nearestVillage}（rm.a:69-85）/{@link MiteVillageRuntime.Door}（ri）。
 * <p>登记：寻路后端为宿主 PathFinder（与 {@link MiteNavigatorFlags#findPath} 同一已登记差异 F-0942/F-0943）；
 * 半径 = 宿主 follow_range（rf.d():54-56 同源；WoodSpider 分支与僵尸无关）。
 */
public class MiteR196MoveThroughVillageGoal extends Goal {
	private final PathfinderMob mob;
	private final double speed;           // qc.b
	private final boolean onlyAtNight;    // qc.e
	private Path path;                    // qc.c
	private MiteVillageRuntime.Door door; // qc.d
	private final List<MiteVillageRuntime.Door> visited = new ArrayList<>(); // qc.f

	public MiteR196MoveThroughVillageGoal(PathfinderMob mob, double speed, boolean onlyAtNight) {
		this.mob = mob;
		this.speed = speed;
		this.onlyAtNight = onlyAtNight;
		this.setFlags(EnumSet.of(Flag.MOVE)); // qc.java:16 a(1)
	}

	@Override
	public boolean canUse() {
		this.trimVisited();                                                  // qc.java:21
		if (this.onlyAtNight && MiteMoon.isDaytime(this.mob.level())) return false; // :22-24
		if (!(this.mob.level() instanceof ServerLevel level)) return false;
		int x = Mth.floor(this.mob.getX()), y = Mth.floor(this.mob.getY()), z = Mth.floor(this.mob.getZ());
		MiteVillageRuntime village = MiteVillageData.get(level).manager().nearestVillage(x, y, z, 0); // :26
		if (village == null) return false;
		this.door = this.findDoor(village, x, y, z);                         // :31
		if (this.door == null) return false;

		MiteNavigatorFlags flags = MiteNavigatorFlags.of(this.mob).install();
		boolean saved = flags.canPathThroughClosedWoodenDoors();             // :36
		flags.setCanPathThroughClosedWoodenDoors(false);                     // :37
		this.path = this.mob.getNavigation().createPath(new BlockPos(this.door.x, this.door.y, this.door.z), 0); // :38 rf.a(d,d,d)
		flags.setCanPathThroughClosedWoodenDoors(saved);                     // :39
		if (this.path != null) return true;

		Vec3 towards = new Vec3(this.door.x, this.door.y, this.door.z);     // :44 rh.a(a,10,7,vec)
		Vec3 random = W07R196GoalSupport.randomPosition(this.mob, 10, 7,
				new Vec3(towards.x - this.mob.getX(), towards.y - this.mob.getY(), towards.z - this.mob.getZ()));
		if (random == null) return false;
		flags.setCanPathThroughClosedWoodenDoors(false);                     // :49
		this.path = this.mob.getNavigation().createPath(BlockPos.containing(random), 0); // :50
		flags.setCanPathThroughClosedWoodenDoors(saved);                     // :51
		return this.path != null;
	}

	@Override
	public boolean canContinueToUse() {
		if (this.mob.getNavigation().isDone()) return false;                 // qc.java:57
		float r = this.mob.getBbWidth() + 4.0F;                              // :61 O + 4.0F
		return this.mob.distanceToSqr(this.door.x, this.door.y, this.door.z) > r * r; // :62
	}

	@Override
	public void start() {
		this.mob.getNavigation().moveTo(this.path, this.speed);              // qc.java:67
	}

	@Override
	public void stop() {
		if (this.mob.getNavigation().isDone()
				|| this.mob.distanceToSqr(this.door.x, this.door.y, this.door.z) < 16.0) { // qc.java:72
			this.visited.add(this.door);
		}
	}

	/** qc.java:77-90 */
	private MiteVillageRuntime.Door findDoor(MiteVillageRuntime village, int x, int y, int z) {
		MiteVillageRuntime.Door best = null;
		int bestDist = Integer.MAX_VALUE;
		for (MiteVillageRuntime.Door d : village.doors()) {
			int dist = d.distanceSq(x, y, z);
			if (dist < bestDist && !this.wasVisited(d)) { best = d; bestDist = dist; }
		}
		return best;
	}

	/** qc.java:92-100 */
	private boolean wasVisited(MiteVillageRuntime.Door d) {
		for (MiteVillageRuntime.Door v : this.visited) {
			if (d.x == v.x && d.y == v.y && d.z == v.z) return true;
		}
		return false;
	}

	/** qc.java:102-106 */
	private void trimVisited() {
		if (this.visited.size() > 15) this.visited.remove(0);
	}
}
