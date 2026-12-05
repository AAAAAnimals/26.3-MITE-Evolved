package com.mite.mixin;

import com.mite.content.MiteSpawnBuckets;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 初始化 R196 敌对刷怪分桶计数（{@code aci.countMobs(deep_only, !deep_only)} 的 y&lt;60 / y≥60 两桶）。
 *
 * <p>Canonical abw:4592-4609 counts every loaded th entity, including persistent entities;
 * aci:17-69 supplies the eligible 17x17 union, including its edge chunks.
 */
@Mixin(NaturalSpawner.class)
public class R196SpawnBucketInitMixin {
	@Inject(method = "createState", at = @At("RETURN"))
	private static void mite$initMonsterBuckets(int spawnableChunkCount, ServerLevel level,
			NaturalSpawner.ChunkGetter chunkGetter, LocalMobCapCalculator localMobCapCalculator,
			CallbackInfoReturnable<NaturalSpawner.SpawnState> cir) {
		NaturalSpawner.SpawnState state = cir.getReturnValue();
		if (!(state instanceof MiteSpawnBuckets buckets)) {
			return;
		}

		buckets.mite$setEligibleChunkCount(com.mite.content.MiteSpawnCap.eligibleChunkCount(level));
		buckets.mite$setMonsterBuckets(com.mite.content.MiteSpawnCap.countHostiles(level, true, false),
				com.mite.content.MiteSpawnCap.countHostiles(level, false, true));
	}
}
