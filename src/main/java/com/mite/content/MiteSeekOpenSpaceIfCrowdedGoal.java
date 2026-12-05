package com.mite.content;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

import net.minecraft.world.entity.ai.goal.Goal;

/**
 * R196 {@code EntityAISeekOpenSpaceIfCrowded}（{@code EntityAISeekOpenSpaceIfCrowded.java:1-114}）。
 *
 * <p>{@code a()}（canUse）：{@code freedom > 0.5} → false；否则 {@code !isCrowded()} ? true : {@code nextInt(freedom<0.25?10:40)==0}。
 * {@code getShortestPathToFreedom()}：{@code attempts 4/16}（拥挤/极挤）、偶数次用 {@code int_17_minus_8}、
 * 奇数次用 {@code int_33_minus_16}（y 用 {@code int_7_minus_3}）采样；将 y 先下沉穿过空气/高草、再上浮穿过石/泥土/草方块；
 * 要求落点下方非水且 {@code !isCrowded(x,y,z)}，取可寻路且终点非拥挤、路径最短者。
 * {@code b()}/{@code c()}/{@code d()}：{@code freedom>0.95} 结束；不拥挤即停；仅拥挤时移动。
 */
public final class MiteSeekOpenSpaceIfCrowdedGoal extends Goal {
	private static final int MAX_PATH_LENGTH = 16;
	private final PathfinderMob mob;
	private final Animal self;
	private int randomNumberIndex;

	public MiteSeekOpenSpaceIfCrowdedGoal(PathfinderMob mob) {
		this.mob = mob;
		this.self = (Animal) mob;
		setFlags(EnumSet.of(Flag.MOVE));
		this.randomNumberIndex = mob.getRandom().nextInt();
	}

	private MiteLivestock livestock() {
		return (MiteLivestock) (Object) self;
	}

	@Override
	public boolean canUse() {
		float freedom = livestock().mite$getFreedom();
		if (freedom > 0.5F) {
			return false;
		}
		if (!MiteLivestockBlocks.isCrowded(self)) {
			return true;
		}
		return self.getRandom().nextInt(freedom < 0.25F ? 10 : 40) == 0;
	}

	/** R196 {@code c():103-108}：仅当拥挤时寻找自由空地并移动。 */
	@Override
	public void start() {
		if (MiteLivestockBlocks.isCrowded(self)) {
			mob.getNavigation().moveTo(getShortestPathToFreedom(), 1.0F);
		}
	}

	/** R196 {@code b():91-101}. */
	@Override
	public boolean canContinueToUse() {
		float freedom = livestock().mite$getFreedom();
		if (freedom > 0.95F) {
			return false;
		}
		if (!MiteLivestockBlocks.isCrowded(self)) {
			mob.getNavigation().stop();
			return true;
		}
		return !mob.getNavigation().isDone();
	}

	/** R196 {@code d():110-113}. */
	@Override
	public void stop() {
		mob.getNavigation().stop();
	}

	private Path getShortestPathToFreedom() {
		Level level = self.level();
		MiteRngTables rng = MiteRngTables.shared(level);
		boolean veryCrowded = livestock().mite$getFreedom() < 0.25F;
		int entityX = Mth.floor(self.getX());
		int entityY = Mth.floor(self.getY());
		int entityZ = Mth.floor(self.getZ());
		Path shortestPath = null;
		int shortestPathLength = -1;
		int numPathsFound = 0;
		int maxNumPaths = veryCrowded ? 2 : 1;
		int attempts = veryCrowded ? 16 : 4;

		for (int attempt = 0; attempt < attempts; attempt++) {
			int dx;
			int dy;
			int dz;
			if (attempt % 2 == 0) {
				dx = rng.int17Minus8[++this.randomNumberIndex & 32767];
				dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
				dz = rng.int17Minus8[++this.randomNumberIndex & 32767];
			} else {
				dx = rng.int33Minus16[++this.randomNumberIndex & 32767];
				dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
				dz = rng.int33Minus16[++this.randomNumberIndex & 32767];
			}

			int x = entityX + dx;
			int y = entityY + dy;
			int z = entityZ + dz;

			for (int i = 0; i < 8; i++) {
				BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
				if (!below.isAir() && !below.is(Blocks.SHORT_GRASS) && !below.is(Blocks.FERN)) {
					break;
				}
				y--;
			}

			for (int i = 0; i < 8; i++) {
				BlockState here = level.getBlockState(new BlockPos(x, y, z));
				if (!here.is(Blocks.STONE) && !here.is(Blocks.DIRT) && !here.is(Blocks.GRASS_BLOCK)) {
					break;
				}
				y++;
			}

			BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
			if (!below.is(Blocks.WATER) && !MiteLivestockBlocks.isCrowded(self, x, y, z)) {
				Path path = mob.getNavigation().createPath(new BlockPos(x, y, z), MAX_PATH_LENGTH);
				if (path != null) {
					Node end = path.getEndNode();
					if (end != null && !MiteLivestockBlocks.isCrowded(self, end.x, end.y, end.z)) {
						int pathLength = path.getNodeCount();
						if (shortestPath == null || pathLength < shortestPathLength) {
							shortestPath = path;
							shortestPathLength = pathLength;
							if (++numPathsFound > maxNumPaths) {
								break;
							}
						}
					}
				}
			}
		}

		return shortestPath;
	}
}
