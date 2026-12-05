package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAISeekWaterIfThirsty}（{@code EntityAISeekWaterIfThirsty.java:1-80}）。
 *
 * <p>{@code a()}（canUse）：非口渴 → false；否则 {@code isNearWaterSource()} ? true : {@code nextInt(desperate?10:very?40:120)<=0}。
 * {@code getMovementPath()}：以 {@code y + P*0.75} 为中心，按口渴程度取 {@code maxCandidates 24/16/8}、{@code maxDistance 48/32/16}
 * 的最近水源候选（{@code getNearestBlockCandidates}），逐个 {@code getPathToXYZ} 并校验终点 {@code isNearWaterSource}；无候选则回退远离路径。
 * {@code c()}/{@code b()}：已在水源旁则停止移动至 {@code water>0.95}。
 */
public final class MiteSeekWaterIfThirstyGoal extends MiteMovementGoal {
	private final Animal self;

	public MiteSeekWaterIfThirstyGoal(PathfinderMob mob) {
		super(mob, 1.0F, false);
		this.self = (Animal) mob;
	}

	private MiteLivestock livestock() {
		return (MiteLivestock) (Object) self;
	}

	@Override
	public boolean canUse() {
		if (!livestock().mite$isThirsty()) {
			return false;
		}
		if (MiteLivestockBlocks.isNearWater(self)) {
			return true;
		}
		int bound = livestock().mite$isDesperateForWater() ? 10 : (livestock().mite$isVeryThirsty() ? 40 : 120);
		return self.getRandom().nextInt(bound) <= 0;
	}

	@Override
	protected Path getMovementPath() {
		boolean veryThirsty = livestock().mite$isVeryThirsty();
		boolean desperate = livestock().mite$isDesperateForWater();
		int maxCandidates = desperate ? 24 : (veryThirsty ? 16 : 8);
		int maxDistance = desperate ? 48 : (veryThirsty ? 32 : 16);
		int[] candidateX = new int[maxCandidates];
		int[] candidateY = new int[maxCandidates];
		int[] candidateZ = new int[maxCandidates];
		double[] candidateDistanceSq = new double[maxCandidates];
		Block[] blockIds = MiteLivestockBlocks.waterBlocks();
		int candidates = MiteLivestockBlocks.nearestBlockCandidates(self.level(),
				(float) self.getX(), (float) (self.getY() + self.getBbHeight() * 0.75F), (float) self.getZ(),
				maxDistance, maxDistance / 8, maxCandidates, blockIds,
				candidateX, candidateY, candidateZ, candidateDistanceSq);

		MiteNavigatorFlags navigator = MiteNavigatorFlags.of(self);
		for (int i = 0; i < candidates; i++) {
			Path path = navigator.findPath(candidateX[i], candidateY[i], candidateZ[i], maxDistance);
			if (path != null) {
				Node end = path.getEndNode();
				if (end != null && MiteLivestockBlocks.isNearWaterAt(self, new BlockPos(end.x, end.y, end.z))) {
					return path;
				}
			}
		}

		return findPathAwayFrom(Mth.floor(self.getX()), Mth.floor(self.getY()), Mth.floor(self.getZ()), 16, 32);
	}

	/** R196 {@code c():60-67}：已在水源旁 → {@code d()}（停止），否则正常开始移动。 */
	@Override
	public void start() {
		if (MiteLivestockBlocks.isNearWater(self)) {
			self.getNavigation().stop();
			return;
		}
		super.start();
	}

	/** R196 {@code b():69-79}. */
	@Override
	public boolean canContinueToUse() {
		if (livestock().mite$getWater() > 0.95F) {
			return false;
		}
		if (MiteLivestockBlocks.isNearWater(self)) {
			self.getNavigation().stop();
			return true;
		}
		return super.canContinueToUse();
	}
}
