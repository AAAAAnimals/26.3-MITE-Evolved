package com.mite.mixin;


import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.BonusChestFeature;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 奖励箱放置（{@code js.java:1342-1353} + {@code aey.java:13-58}）替换现代
 * {@code BonusChestFeature.place}（现代是"打乱整块 16×16 列顺序 + 固定南向 4 火把 + 战利品表"）。
 *
 * <p>触发链相同：现代 {@code MinecraftServer.setInitialSpawn:516-521} 在 {@code generateBonusChest}
 * 开关打开时调用 {@code feature.value().place(level, generator, level.getRandom(), spawnPos)}；
 * canonical 是 {@code WorldServer.k()} 在 {@code worldSettings.c()} 为真时跑
 * {@code aey.a(world, world.s, x, i(x,z)+1, z)} 共 10 次。两者入口一致，仅算法不同，故在此整体替换。</p>
 */
@Mixin(BonusChestFeature.class)
public abstract class BonusChestFeatureMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void mite$r196BonusChest(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin,
			CallbackInfoReturnable<Boolean> cir) {
		if (generator instanceof com.mite.content.MiteOverworldChunkGenerator) {
			// acd.g starts false and its only setter writes false: no R196 bonus chest or RNG.
			cir.setReturnValue(false);
		}
	}
}
