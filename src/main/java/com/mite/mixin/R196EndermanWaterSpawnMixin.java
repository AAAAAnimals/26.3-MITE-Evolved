package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 末影人（{@code tg}，`nt:184` `"Enderman"`）水中生成限制：
 * {@code tg.canSpawnInShallowWater():467-469} = false → {@code og:908} {@code !world.d(bbox)}（包围盒内不得有液体材料：水或岩浆）。
 *
 * <p>现代 {@code Enderman} 未声明 spawn 规则方法（用 {@code Monster.checkMonsterSpawnRules}），
 * 故 mixin 落点为该静态方法并**以 {@code type == ENDERMAN} 为门**，避免影响其它生物。
 *
 * <p>tg:14 与 nn:238-240 的浮点尺寸构造包围盒；abw.d/asx:582-611 按 floor(min)..ceil(max)-1
 * 扫描液体材料，不把含水固体视为液体。
 */
@Mixin(Monster.class)
public class R196EndermanWaterSpawnMixin {
	@ModifyReturnValue(method = "checkMonsterSpawnRules", at = @At("RETURN"))
	private static boolean mite$r196EndermanNoWaterSpawn(boolean original, EntityType<? extends Mob> type,
			ServerLevelAccessor level, EntitySpawnReason spawnReason, BlockPos pos, RandomSource random) {
		if (type != EntityTypes.ENDERMAN) {
			return original;
		}

		if (!original) return false;
		// tg:14 size(0.6F,2.9F); abw.d/asx:582-611 scans floor(min)..ceil(max)-1.
		var box = new net.minecraft.world.phys.AABB(pos.getX() + 0.5 - (double)(0.6F / 2.0F), pos.getY(),
				pos.getZ() + 0.5 - (double)(0.6F / 2.0F), pos.getX() + 0.5 + (double)(0.6F / 2.0F),
				pos.getY() + (double)2.9F, pos.getZ() + 0.5 + (double)(0.6F / 2.0F));
		for (int x = net.minecraft.util.Mth.floor(box.minX); x < (int)Math.ceil(box.maxX); x++) {
			for (int y = net.minecraft.util.Mth.floor(box.minY); y < (int)Math.ceil(box.maxY); y++) {
				for (int z = net.minecraft.util.Mth.floor(box.minZ); z < (int)Math.ceil(box.maxZ); z++) {
					if (level.getBlockState(new BlockPos(x, y, z)).liquid()) return false;
				}
			}
		}
		return true;
	}
}
