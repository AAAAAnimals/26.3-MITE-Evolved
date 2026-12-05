package com.mite.client;

import java.util.Set;

import com.mite.content.MiteGrass;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * canonical {@code aon.c(acf,x,y,z):66-92} 的草方块着色：取 3×3 群系草色平均，再按
 * {@code trampling_effect = getTramplingEffect(tramplings)} 向棕 (134,96,67) 线性插值。
 *
 * <p>未践踏（effect == 0）时与原版 {@code BlockTintSources.grassBlock()} 完全一致，保证外观不变；
 * 仅当 {@code tramplings ≥ 4}（effect &gt; 0）时呈践踏褐化。以 {@code Blocks.GRASS_BLOCK} 注册替换原版草色源
 * （见 {@code com.mite.mixin.client.BlockColorsMixin}）。
 */
public final class MiteGrassTintSource implements BlockTintSource {
	// canonical aon.c:86-88 的棕化目标分量。
	private static final float TRAMPLED_R = 134.0F;
	private static final float TRAMPLED_G = 96.0F;
	private static final float TRAMPLED_B = 67.0F;

	@Override
	public int color(BlockState state) {
		return GrassColor.getDefaultColor();
	}

	@Override
	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		int base = BiomeColors.getAverageGrassColor(level, pos);
		float effect = MiteGrass.getTramplingEffect(MiteGrass.getTramplings(state));
		if (effect <= 0.0F) {
			return base;
		}

		int r = (base >> 16) & 0xFF;
		int g = (base >> 8) & 0xFF;
		int b = base & 0xFF;
		float weightGrass = 1.0F - effect;
		r = (int) (r * weightGrass + TRAMPLED_R * effect);
		g = (int) (g * weightGrass + TRAMPLED_G * effect);
		b = (int) (b * weightGrass + TRAMPLED_B * effect);
		// Bare RGB would give the grass side overlay zero vertex alpha.
		return ARGB.color(r, g, b);
	}

	@Override
	public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		// canonical 原版 grassBlock() 的破坏粒子色为 -1（不着色）。
		return -1;
	}

	@Override
	public Set<Property<?>> relevantProperties() {
		// 践踏次数会改变颜色，纳入缓存键，避免复用陈旧色。
		return Set.of(MiteGrass.TRAMPLINGS);
	}
}
