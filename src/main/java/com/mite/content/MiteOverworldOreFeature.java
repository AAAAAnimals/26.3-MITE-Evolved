package com.mite.content;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * S1-062 生产入口：注册为 {@code mite:overworld_ores} 的 Feature 类型。
 *
 * <p>{@link Feature#place} 在区块装饰期对该区块调用一次；本类**忽略**现代传入的 {@code random}
 * （那是现代 feature seed），改用 canonical 的独立种子链：{@code acu.a:67-80}
 * {@code seed = (int)(chunkX + chunkZ*65536) + world.H()*4294967296L}，由
 * {@link MiteOreWorldAdapter#decorateChunk} 内部以 {@code java.util.Random} 重建。
 *
 * <p>canonical {@code acu.a()} 中矿脉序列（{@code b()}）是该 seed 的**首个**消费者
 * （{@code a():82-84}），故自持 RNG 与 canonical 随机链等价（序列内容另见接入层边界说明）。
 */
public final class MiteOverworldOreFeature implements Feature {
	public static final MiteOverworldOreFeature INSTANCE = new MiteOverworldOreFeature();
	public static final MapCodec<MiteOverworldOreFeature> CODEC = MapCodec.unit(INSTANCE);

	private MiteOverworldOreFeature() {
	}

	@Override
	public MapCodec<? extends Feature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		// origin = 区块装饰原点（aet:451-455 的 var4/var5 = chunkIndex*16 方块坐标）。
		int chunkX = origin.getX() >> 4;
		int chunkZ = origin.getZ() >> 4;
		MiteOreWorldAdapter.decorateChunk(level, chunkX, chunkZ);
		return true;
	}
}
