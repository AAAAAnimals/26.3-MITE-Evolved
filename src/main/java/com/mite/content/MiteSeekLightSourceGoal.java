package com.mite.content;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * R196 {@code EntityAISeekLitTorch}（暗影系生物寻光）。
 *
 * <pre>
 * canUse:    task_owner.aD().nextInt(task_owner instanceof EntityShadow ? 40 : 200) &lt;= 0
 * canContinue: !navigation.isDone()
 * start:     螺旋枚举 16 水平 × 4 垂直内最多 8 个火把/红石火把/南瓜灯候选（不按距离排序），
 *            逐候选取路径并验证路径终点 3×(3+身高)×3 邻灯，第一条通过即导航（R196 findPathToLitTorch）
 * stop:      navigation.stop()
 * </pre>
 *
 * <p>R196 {@code a(3)}（mutex bits 3）→ 现代 {@code Goal.Flag.MOVE + LOOK}。
 */
public final class MiteSeekLightSourceGoal extends Goal {
	private final Mob mob;
	private final float speed;
	private final boolean frequent;
	// canonical EntityAISeekLitTorch:4,10：虽然后续未读，仍保留构造时的 RNG 消费。
	private final int randomNumberIndex;

	public MiteSeekLightSourceGoal(Mob mob, float speed) {
		this.mob = mob;
		this.speed = speed;
		this.frequent = mob instanceof MiteShadow;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		this.randomNumberIndex = mob.getRandom().nextInt();
	}

	@Override
	public boolean canUse() {
		return this.mob.getRandom().nextInt(this.frequent ? 40 : 200) <= 0;
	}

	@Override
	public boolean canContinueToUse() {
		return !this.mob.getNavigation().isDone();
	}

	@Override
	public void start() {
		// canonical EntityAISeekLitTorch.c():64-66：即使候选为0/无路径也调用 navigator.a，
		// 现代 moveTo(null, speed) 走 path=null 分支（PathNavigation.java:192-196），同样清旧路径。
		this.mob.getNavigation().moveTo(this.findPathToLitTorch(), (double) this.speed);
	}

	/**
	 * R196 {@code EntityAISeekLitTorch.findPathToLitTorch:18-56}：最多 8 个候选（螺旋顺序，不排序），
	 * 逐候选取 {@code getPathToXYZ(...,16)}（{@code rf.java:62-64} → 现代 {@code createPath(BlockPos, 16)}），
	 * 取路径 final point（{@code alf.c():20-22} → {@code Path.getEndNode()}），第一条终点邻灯的路径即返回。
	 */
	private net.minecraft.world.level.pathfinder.Path findPathToLitTorch() {
		int maxCandidates = 8;
		int maxDistance = 16;
		java.util.List<BlockPos> candidates = MiteLightSources.getNearestBlockCandidates(
				this.mob, maxDistance, maxDistance / 4, maxCandidates);

		if (candidates.isEmpty()) {
			return null;
		}

		for (BlockPos candidate : candidates) {
			// canonical max_range=16 → 现代 maxPathLength=16（PathNavigation.createPath(BlockPos, reachRange, maxPathLength):
			// mc-26.3-src PathNavigation.java:128-129）；reachRange 亦传 16，属适配近似（canonical 无对应参数，未验证边界）。
			net.minecraft.world.level.pathfinder.Path path = this.mob.getNavigation()
					.createPath(candidate, maxDistance, maxDistance);
			net.minecraft.core.BlockPos finalPoint = null;

			if (path != null) {
				net.minecraft.world.level.pathfinder.Node endNode = path.getEndNode();
				if (endNode != null) {
					finalPoint = endNode.asBlockPos();
				}
			}

			if (finalPoint != null && MiteLightSources.isNearLitTorch(this.mob, finalPoint.getX(), finalPoint.getY(), finalPoint.getZ())) {
				return path;
			}
		}

		return null;
	}

	@Override
	public void stop() {
		this.mob.getNavigation().stop();
	}
}
