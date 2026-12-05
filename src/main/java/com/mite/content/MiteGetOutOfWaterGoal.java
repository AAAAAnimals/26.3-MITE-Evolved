package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAIGetOutOfWater}（{@code EntityAIGetOutOfWater.java:1-81}）。
 *
 * <p>{@code a()}（canUse）：{@code RNG.chance_in_16[++idx]} 未命中 → false；家畜且口渴 → false；
 * 否则 {@code breathesAir() && !aA() && H()}（非水生、且处于**水材质**净水；NF-017 起按 {@code nn.I():1388-1407} 的材质口径判，不再用平台流体态）。{@code getMovementPath()}：
 * 16 次随机采样（{@code int_max % domain - 16}、{@code int_7_minus_3}），将采样点下沉/上浮至可站位，要求
 * 「空气且含液视为可过、下方固体、无生物占位」，取可寻路且更近者；终点同样校验。{@code b()}：家畜口渴则停止。
 *
 * <p><b>登记（适配/未接）</b>：R196 无合适路径时回退 {@code findPathTowardXYZ(spawn)}——现代 {@code Mob}
 * 无出生点字段，暂返回 null（罕见分支）；{@code isSolid}/{@code isInRain} 映射见 {@link MiteAiWorld}。
 */
public final class MiteGetOutOfWaterGoal extends MiteMovementGoal {
	private static final int MAX_PATH_LENGTH = 16;
	private final PathfinderMob self;

	public MiteGetOutOfWaterGoal(PathfinderMob mob) {
		super(mob, 1.0F, true);
		this.self = mob;
	}

	@Override
	public boolean canUse() {
		// EntityAIGetOutOfWater.java:10 `if (this.task_owner.n instanceof uf) return false;`。
		// R196 的 n 是唯一的「被骑乘」槽（nn.java:2084 `par1Entity.n = this;`，2085 同槽只存一个乘客），
		// 故此处映射到现代的主乘客槽 getFirstPassenger()（宿主
		// reference/mc-26.3-src/net/minecraft/world/entity/Entity.java:3653 public @Nullable Entity getFirstPassenger()），
		// 与 Entity.java:2580 的 controlling-passenger 语义一致；不能用「任意乘客 instanceof Player 就 true」，
		// 那会把 R196 无法表达的多乘客情形也算进早退门。
		// 门位于共享 RNG 表与 per-goal 索引推进之前（canonical :10 先于 :12 的 ++random_number_index）。
		if (self.getFirstPassenger() instanceof net.minecraft.world.entity.player.Player) {
			return false;
		}
		MiteRngTables rng = MiteRngTables.shared(self.level());
		if (!rng.chanceIn16[++this.randomNumberIndex & 32767]) {
			return false;
		}
		if ((self instanceof MiteLivestock livestock && livestock.mite$isThirsty())) {
			return false;
		}
		// NF-017（2026-10-27）：canonical `EntityAIGetOutOfWater.java:17` 判 `H()` = `nn:1368-1370` 的 `ae`，
		// 而 `ae` 由 `nn.I():1388-1407` 按**水方块材质**（`akc.h`）写入；平台 `isInWater()` 是流体态口径
		// （waterlogged 方块也算水）⇒ 改用 MiteFluidQuery 材质扫描；entity=null ⇒ push=false，只读判定（同 H()）。
		return MiteAiWorld.breathesAir(self) && !MiteAiWorld.isAquatic(self)
				&& MiteFluidQuery.scanWater(MiteFluidQuery.skewWaterBox(self.getBoundingBox()), null, self.level(), false);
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
					&& !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, true)
					&& !MiteAiWorld.occupiedByLivingEntity(level, trialX, trialY, trialZ)) {
				double distanceSq = MiteAiWorld.distSq(dx, dy, dz);
				if (selected == null || distanceSq < bestDistanceSq) {
					Path path = MiteNavigatorFlags.of(self).findPath(trialX, trialY, trialZ, MAX_PATH_LENGTH);
					if (path != null) {
						Node end = path.getEndNode();
						if (end != null
								&& !MiteAiWorld.isAirOrPassableBlock(level, end.x, end.y - 1, end.z, true)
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

		// R196 EntityAIGetOutOfWater:70-72：无合适路径时回退 findPathTowardXYZ(spawn, 16, true)。
		if (selected == null && self instanceof MiteSpawnPoint spawn) {
			selected = findPathToward(spawn.mite$spawnX(), spawn.mite$spawnY(), spawn.mite$spawnZ(), MAX_PATH_LENGTH);
		}

		return selected;
	}

	@Override
	public boolean canContinueToUse() {
		return (self instanceof MiteLivestock livestock && livestock.mite$isThirsty()) ? false : super.canContinueToUse();
	}
}
