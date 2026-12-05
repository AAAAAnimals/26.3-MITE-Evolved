package com.mite.mixin;

import com.mite.content.MiteSpawnRate;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 每 tick 生成概率门（{@code aci.performRandomLivingEntitySpawning:447-483}）：
 * 敌对 10%/17%（×速率修正）、和平/动物 {@code timeOfDay % 400 == 0}。
 * 现代 {@code NaturalSpawner.spawnCategoryForChunk} 每 tick 每类别每区块调用一次，无概率门
 * → 在此按类别拦截（每 tick 决策在 {@link MiteSpawnRate} 内按 gameTime 缓存，避免按区块重复抽取）。
 */
@Mixin(NaturalSpawner.class)
public class R196SpawnRateMixin {
	@Inject(method = "spawnCategoryForChunk", at = @At("HEAD"), cancellable = true)
	private static void mite$r196SpawnRateGate(MobCategory category, ServerLevel level, LevelChunk chunk,
			NaturalSpawner.SpawnPredicate extraTest, NaturalSpawner.AfterSpawnCallback spawnCallback,
			CallbackInfo ci) {
		if (!MiteSpawnRate.allows(level, category)) {
			ci.cancel();
		}
	}
}
