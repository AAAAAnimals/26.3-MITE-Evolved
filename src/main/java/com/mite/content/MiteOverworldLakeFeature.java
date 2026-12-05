package com.mite.content;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * S1-063 Feature 入口（**已被生成器 population 序列取代**，见下）。
 *
 * <p>原实现：作为 {@code mite:overworld_lakes} placed-feature 每区块调用一次，并按 canonical {@code aet.a:456-459}
 * 重建该区块 Random 的**初始**种子后调用 {@link MiteLakeGenerator#generateLakes}。
 *
 * <p><b>2026-10-11 变更</b>：canonical {@code aet.a:468-497} 的 4× 湖泊与结构 ({@code 461-466})、地牢 ({@code 499-503})
 * 共用**同一个** {@code k}（结构后状态）。原 feature 使用初始种子，湖泊位置与 canonical 全局随机流不一致。
 * 现改由 {@code MiteOverworldChunkGenerator.applyBiomeDecoration} 在 {@code populationRandom} 上按序运行
 * 结构→湖泊→地牢；本类与 {@link MiteLakeGenerator} 保留（湖体逻辑由 population 序列直接调用），
 * 其 Feature 类型仍注册（placed_feature JSON 引用 codec），但**不再 attach 到任何生物群系**。
 */
public final class MiteOverworldLakeFeature implements Feature {
	public static final MiteOverworldLakeFeature INSTANCE = new MiteOverworldLakeFeature();
	public static final MapCodec<MiteOverworldLakeFeature> CODEC = MapCodec.unit(INSTANCE);

	private MiteOverworldLakeFeature() {
	}

	@Override
	public MapCodec<? extends Feature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		int chunkX = origin.getX() >> 4;
		int chunkZ = origin.getZ() >> 4;
		long worldSeed = level.getSeed();

		java.util.Random tmp = new java.util.Random(worldSeed);
		long v7 = tmp.nextLong() / 2L * 2L + 1L;
		long v9 = tmp.nextLong() / 2L * 2L + 1L;
		java.util.Random k = new java.util.Random((chunkX * v7 + chunkZ * v9) ^ worldSeed);

		MiteLakeWorldAdapter world = new MiteLakeWorldAdapter(level);
		MiteLakeGenerator.generateLakes(world, k, chunkX * 16, chunkZ * 16, false, Math::random);
		return true;
	}
}
