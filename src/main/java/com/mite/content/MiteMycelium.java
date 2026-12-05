package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code aof.checkForMyceliumConditions:310-320} + {@code apj.canConvertBlockBelowToMycelium:77-95}
 * 的集中适配（棕蘑菇 {@code aqz.ak}）。
 *
 * <p>该检查**不把农田换成菌丝**；满足条件时仅准备奖励（{@code kp.makeMycelium}，端口尚无成就基建，标未完成）。
 */
public final class MiteMycelium {
	private MiteMycelium() {
	}

	/**
	 * canonical {@code aof.checkForMyceliumConditions:310-320}：检查农田上方是否有可转化为菌丝的条件；
	 * 满足且 {@code player!=null} 时发 {@code kp.makeMycelium} 奖励。**不直接转换方块**。
	 */
	public static boolean checkForMyceliumConditions(Level level, BlockPos farmPos, Player player) {
		if (canConvertBlockBelowToMycelium(level, farmPos.above())) {
			if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
				// canonical aof:312-314 player.a(kp.makeMycelium)。
				MiteAchievementGrant.grant(serverPlayer,
						MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 124)); // kp.makeMycelium
			}
			return true;
		}
		return false;
	}

	/**
	 * canonical {@code apj.canConvertBlockBelowToMycelium:77-95}：
	 * (x,y,z) 须为棕蘑菇，其下须为农田且**湿值!=0 且已施肥**，且蘑菇位**非室外**且光照适宜（组合光 {@code <=13}）。
	 *
	 * <p>{@code isOutdoors} 经 {@link MiteOutdoors}（49 格算法）；光照经 {@link MiteMushroomLegality#lightLevelSuitable}
	 * 复用集中 {@code world.m}（组合光）适配，不另写公式；{@code outdoors=true} 时短路不读光照。
	 */
	public static boolean canConvertBlockBelowToMycelium(Level level, BlockPos mushroomPos) {
		if (!level.getBlockState(mushroomPos).is(Blocks.BROWN_MUSHROOM)) {
			return false;
		}
		BlockPos farmPos = mushroomPos.below();
		BlockState farm = level.getBlockState(farmPos);
		if (!farm.is(Blocks.FARMLAND)) {
			return false;
		}
		int wetness = farm.getValue(FarmlandBlock.MOISTURE);
		if (wetness == 0 || !MiteFarmland.isFertilized(farm)) {
			return false;
		}
		// canonical：!isOutdoors(x,y,z) && isLightLevelSuitable(x,y,z)（棕蘑菇 ak）。
		if (MiteOutdoors.isOutdoors(level, mushroomPos)) {
			return false;
		}
		return MiteMushroomLegality.lightLevelSuitable(level, mushroomPos, true);
	}
}
