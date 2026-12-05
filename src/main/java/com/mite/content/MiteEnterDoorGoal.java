package com.mite.content;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * R196 {@code qo}（{@code qo.java:1-46}）：村民夜间进入村庄门节点的 goal。
 *
 * <p>门节点载体见 {@link MiteVillageRuntime.Door}（canonical {@code ri.java:1-63}：insideDistanceSq=ri.c、
 * isInside=ri.a、removed=ri.g、restrictionCounter=ri.h/e）；门查找走 {@code rj.java:130 b(x,y,z)}（最近门，按 ri.b 距离）。
 * 导航标志经 {@link MiteNavigatorFlags}（canonical {@code rf}）落地，不再直接改写现代 navigation 状态。
 */
public final class MiteEnterDoorGoal extends Goal {
	/** canonical {@code qo.a()}：{@code this.b.c(x,y,z) < 2.25}（距离平方 ⇒ 1.5 格）。 */
	private static final double ENTER_DISTANCE_SQ = 2.25D;
	/** canonical {@code qo.a()}：村庄查找半径 16（端口退化为门方块搜索半径）。 */
	private static final int SEARCH_RADIUS = 16;

	private final PathfinderMob mob;
	private MiteVillageRuntime.Door door;
	private boolean relaxed;

	public MiteEnterDoorGoal(PathfinderMob mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (!(this.mob.level() instanceof ServerLevel level) || MiteMoon.isDaytime(level)) return false;
		BlockPos pos = this.mob.blockPosition();
		MiteVillageRuntime village = MiteVillageData.get(level).manager().nearestVillage(
				pos.getX(), pos.getY(), pos.getZ(), SEARCH_RADIUS);
		if (village == null) return false;
		this.door = village.nearestDoor(pos.getX(), pos.getY(), pos.getZ());
		return this.door != null && this.door.insideDistanceSq(pos.getX(), pos.getY(), pos.getZ()) < ENTER_DISTANCE_SQ;
	}

	@Override
	public boolean canContinueToUse() {
		return this.mob.level() instanceof ServerLevel level && !MiteMoon.isDaytime(level)
				&& this.door != null && !this.door.removed
				&& this.door.isInside(this.mob.blockPosition().getX(), this.mob.blockPosition().getZ());
	}

	@Override
	public boolean requiresUpdateEveryTick() { return true; }

	@Override
	public void tick() { if (this.door != null) this.door.incrementRestrictionCounter(); }

	/** qo.java:30-33 / :36-40 -> rf.java:30-40：进入门时同时关掉 k（闭木门）与 j（开木门）两个标志。 */
	@Override
	public void start() {
		MiteNavigatorFlags flags = MiteNavigatorFlags.of(this.mob).install();
		flags.setCanPathThroughClosedWoodenDoors(false); // qo.java:31 this.a.k().b(false)（k → rf.b(bool)）
		flags.setCanPassOpenWoodenDoors(false);          // qo.java:32 this.a.k().c(false)（j → rf.c(bool)）
	}

	@Override
	public void stop() {
		// qo.java:37-38 无条件置 true（不还原进入前的值，canonical 就是这样写的）
		MiteNavigatorFlags flags = MiteNavigatorFlags.of(this.mob);
		flags.setCanPathThroughClosedWoodenDoors(true);  // qo.java:37 this.a.k().b(true)
		flags.setCanPassOpenWoodenDoors(true);           // qo.java:38 this.a.k().c(true)
		this.door = null;
	}

}
