package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAISeekShelterFromRain}（{@code EntityAISeekShelterFromRain.java:1-73}）。
 *
 * <p>{@code a()}（canUse）：{@code RNG.chance_in_16[++idx]} 未命中 → false；家畜且口渴 → false；否则 {@code isInRain()}。
 * {@code getMovementPath()}：16 次随机采样（{@code int_max % domain - 16}、{@code int_7_minus_3}），
 * 要求「可站位、不淋雨、无生物占位」，取可寻路且更近者；终点同样校验。{@code b()}：家畜口渴则停止。
 *
 * <p>映射见 {@link MiteAiWorld}（{@code isInRain}/{@code isAirOrPassableBlock} 适配）。
 */
public final class MiteSeekShelterFromRainGoal extends MiteMovementGoal {
	private static final int MAX_PATH_LENGTH = 16;
	private final PathfinderMob self;

	public MiteSeekShelterFromRainGoal(PathfinderMob mob) {
		// 既有登记方（家畜/马）使用 canonical 的 1.0F。
		this(mob, 1.0F);
	}

	/**
	 * canonical 的移动速度是构造参数：{@code EntityAISeekShelterFromRain(og owner, float movement_speed,
	 * boolean swim_if_necessary)}（{@code EntityAISeekShelterFromRain.java:4-6}）。
	 * 村民登记为 {@code 0.6F}（{@code ub.java:47 c.a(4, new EntityAISeekShelterFromRain(this, 0.6F, true))}）。
	 */
	public MiteSeekShelterFromRainGoal(PathfinderMob mob, float movementSpeed) {
		super(mob, movementSpeed, true);
		this.self = mob;
	}

	@Override
	public boolean canUse() {
		MiteRngTables rng = MiteRngTables.shared(self.level());
		if (!rng.chanceIn16[++this.randomNumberIndex & 32767]) {
			return false;
		}
		if ((self instanceof MiteLivestock livestock && livestock.mite$isThirsty())) {
			return false;
		}
		return MiteAiWorld.isInRain(self.level(), Mth.floor(self.getX()),
				Mth.floor(self.getY() + self.getBbHeight()), Mth.floor(self.getZ()));
	}

	@Override
	protected Path getMovementPath() {
		Level level = self.level();
		MiteRngTables rng = MiteRngTables.shared(level);
		int originX = Mth.floor(self.getX());
		int originY = Mth.floor(self.getY());
		int originZ = Mth.floor(self.getZ());
		double bestDistanceSq = 0.0;
		Path selected = null;
		int domainSize = MAX_PATH_LENGTH * 2 + 1;

		for (int attempt = 0; attempt < 16; attempt++) {
			int dx = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
			int dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
			int dz = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
			int trialX = originX + dx;
			int trialY = originY + dy;
			int trialZ = originZ + dz;

			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
				trialY--;
			}
			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
				trialY++;
			}

			if (MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false)
					&& !MiteAiWorld.isInRain(level, trialX, trialY, trialZ)
					&& !MiteAiWorld.occupiedByLivingEntity(level, trialX, trialY, trialZ)) {
				double distanceSq = MiteAiWorld.distSq(dx, dy, dz);
				if (selected == null || distanceSq < bestDistanceSq) {
					Path path = self.getNavigation().createPath(new BlockPos(trialX, trialY, trialZ), MAX_PATH_LENGTH);
					if (path != null) {
						Node end = path.getEndNode();
						if (end != null
								&& !MiteAiWorld.isInRain(level, end.x, end.y, end.z)
								&& !MiteAiWorld.occupiedByLivingEntity(level, end.x, end.y, end.z)) {
							double endDistanceSq = MiteAiWorld.distSq(end.x - originX, end.y - originY, end.z - originZ);
							if (selected == null || endDistanceSq < bestDistanceSq) {
								bestDistanceSq = endDistanceSq;
								selected = path;
							}
						}
					}
				}
			}
		}

		return selected;
	}

	@Override
	public boolean canContinueToUse() {
		return (self instanceof MiteLivestock livestock && livestock.mite$isThirsty()) ? false : super.canContinueToUse();
	}
}
