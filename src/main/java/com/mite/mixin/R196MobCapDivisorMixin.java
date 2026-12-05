package com.mite.mixin;

import net.minecraft.world.level.NaturalSpawner;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * R196 刷怪上限除数（{@code aci.java:110}）：{@code creature_limit = creature_type.b() * this.a.size() / 256}
 * （{@code this.a.size()} = 玩家周围 17×17 合格区块并集）。
 *
 * <p>现代 {@code NaturalSpawner.SpawnState.canSpawnForCategoryGlobal} 用
 * {@code category.getMaxInstancesPerChunk() * spawnableChunkCount / MAGIC_NUMBER}（{@code MAGIC_NUMBER = 17² = 289}）。
 * 本 mixin 把除数改为 R196 的 256（其余结构一致）。
 *
 * <p><b>未完成（登记）</b>：R196 的 {@code deep_only}（y&lt;60）双上限与 {@code creature_limit *= 2}、
 * 以及 {@code y>=60}/{@code y<60} 分桶计数（{@code aci:111-123/142}）未接入——现代为单桶计数。
 */
@Mixin(NaturalSpawner.SpawnState.class)
public class R196MobCapDivisorMixin {
	@ModifyExpressionValue(method = "canSpawnForCategoryGlobal", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/level/NaturalSpawner;MAGIC_NUMBER:I"))
	private int mite$r196MobCapDivisor(int original) {
		return 256; // R196 aci:110
	}
}
