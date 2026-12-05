package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAISeekFoodIfHungry}（{@code EntityAISeekFoodIfHungry.java:1-78}）。
 *
 * <p>{@code a()}（canUse）：非饥饿 → false；否则 {@code isNearFood()} ? true : {@code nextInt(desperate?10:very?40:120)<=0}。
 * {@code getMovementPath()}：按饥饿程度取 {@code maxCandidates 24/16/8}、{@code maxDistance 48/32/16}
 * 的最近食物候选（{@code getFoodBlockIDs}），逐个 {@code getPathToXYZ} 并校验终点 {@code isNearFood}；无候选则回退远离路径。
 * {@code c()}/{@code b()}：已在食物旁则停止移动至 {@code food>0.95}。
 */
public final class MiteSeekFoodIfHungryGoal extends MiteMovementGoal {
	private final Animal self;

	public MiteSeekFoodIfHungryGoal(PathfinderMob mob) {
		super(mob, 1.0F, true);
		this.self = (Animal) mob;
	}

	private MiteLivestock livestock() {
		return (MiteLivestock) (Object) self;
	}

	@Override
	public boolean canUse() {
		if (!livestock().mite$isHungry()) {
			return false;
		}
		if (MiteLivestockBlocks.isNearFood(self, 0.0F)) {
			return true;
		}
		int bound = livestock().mite$isDesperateForFood() ? 10 : (livestock().mite$isVeryHungry() ? 40 : 120);
		return self.getRandom().nextInt(bound) <= 0;
	}

	@Override
	protected Path getMovementPath() {
		boolean veryHungry = livestock().mite$isVeryHungry();
		boolean desperate = livestock().mite$isDesperateForFood();
		int maxCandidates = desperate ? 24 : (veryHungry ? 16 : 8);
		int maxDistance = desperate ? 48 : (veryHungry ? 32 : 16);
		int[] candidateX = new int[maxCandidates];
		int[] candidateY = new int[maxCandidates];
		int[] candidateZ = new int[maxCandidates];
		double[] candidateDistanceSq = new double[maxCandidates];
		Block[] blockIds = MiteLivestockBlocks.foodBlocks(self);
		int candidates = MiteLivestockBlocks.nearestBlockCandidates(self.level(),
				(float) self.getX(), (float) (self.getY() + self.getBbHeight() * 0.75F), (float) self.getZ(),
				maxDistance, maxDistance / 8, maxCandidates, blockIds,
				candidateX, candidateY, candidateZ, candidateDistanceSq);

		for (int i = 0; i < candidates; i++) {
			Path path = self.getNavigation().createPath(
					new BlockPos(candidateX[i], candidateY[i], candidateZ[i]), maxDistance);
			if (path != null) {
				Node end = path.getEndNode();
				if (end != null && MiteLivestockBlocks.isNearFoodAt(self, new BlockPos(end.x, end.y, end.z), 0.0F)) {
					return path;
				}
			}
		}

		return findPathAwayFrom(Mth.floor(self.getX()), Mth.floor(self.getY()), Mth.floor(self.getZ()), 16, 32);
	}

	/** R196 {@code c():60-65}：已近食 → 不开始（不显式停导航）。 */
	@Override
	public void start() {
		if (!MiteLivestockBlocks.isNearFood(self, 0.0F)) {
			super.start();
		}
	}

	/** R196 {@code b():67-77}. */
	@Override
	public boolean canContinueToUse() {
		if (livestock().mite$getFood() > 0.95F) {
			return false;
		}
		if (MiteLivestockBlocks.isNearFood(self, 0.0F)) {
			self.getNavigation().stop();
			return true;
		}
		return super.canContinueToUse();
	}
}
