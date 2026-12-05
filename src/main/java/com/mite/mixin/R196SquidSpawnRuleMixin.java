package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * SF-0060：R196 鱿鱼的生成位置门是 {@code 45 &lt; y &lt; 63} **且** 以 2.0 扩张的盒子内**全部是水**，通过后才走基类
 * {@code nk.getCanSpawnHere(boolean)}（canonical {@code sc.java:256-263}：{@code !(v <= 45.0) && !(v >= 63.0)}，随后
 * {@code this.q.isOnlyWater(this.E.b(2.0,2.0,2.0))}，否则 false，再 {@code super.getCanSpawnHere(perform_light_check)}）。
 *
 * <p>现代鱿鱼沿用 {@code WaterAnimal.checkSurfaceWaterAnimalSpawnRules}（sea level 63 附近的水面窗口、逐列上下水检查，
 * 且无 2 格扩张全水门）⇒ 全水层 y=47 原版可生成而现代拒绝、y=63 现代可而原版拒绝。本注入在 HEAD 用 R196 规则覆盖。
 */
@Mixin({WaterAnimal.class, net.minecraft.world.entity.animal.AgeableWaterCreature.class})
public class R196SquidSpawnRuleMixin {
	@Inject(method = {"checkSurfaceWaterAnimalSpawnRules", "checkSurfaceAgeableWaterCreatureSpawnRules"}, at = @At("HEAD"), cancellable = true, require = 1)
	private static void mite$r196SquidSpawnRule(EntityType<?> type, LevelAccessor level,
			EntitySpawnReason spawnReason, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
		if (!EntityTypes.SQUID.equals(type)) {
			return;
		}

		int y = pos.getY();
		if (y <= 45 || y >= 63) {
			cir.setReturnValue(false);
			return;
		}

		// canonical sc.java:259：E.b(2.0,2.0,2.0) 以实体包围盒三轴各扩 2.0，要求整盒只有水（isOnlyWater）。
		AABB box = new AABB(pos.getX() - 1.975, y - 2.0, pos.getZ() - 1.975,
				pos.getX() + 2.975, y + 2.95, pos.getZ() + 2.975); // J13-01: sc 0.95 bbox centred at x+0.5 expanded 2 ⇒ 5³ blocks
		if (!mite$isOnlyWater(level, box)) {
			cir.setReturnValue(false);
			return;
		}

		// sc -> se.getCanSpawnHere only checks live blocksBuilding entities at the instance phase.
		// Mob.checkMobSpawnRules instead requires spawnable ground under water, which R196 never does.
		cir.setReturnValue(true);
	}

	private static boolean mite$isOnlyWater(LevelAccessor level, AABB box) {
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int x = (int) Math.floor(box.minX); x < (int) Math.ceil(box.maxX); x++) {
			for (int y = (int) Math.floor(box.minY); y < (int) Math.ceil(box.maxY); y++) {
				for (int z = (int) Math.floor(box.minZ); z < (int) Math.ceil(box.maxZ); z++) {
					cursor.set(x, y, z);
					if (!level.getBlockState(cursor).is(net.minecraft.world.level.block.Blocks.WATER)) {
						return false;
					}
				}
			}
		}

		return true;
	}
}
