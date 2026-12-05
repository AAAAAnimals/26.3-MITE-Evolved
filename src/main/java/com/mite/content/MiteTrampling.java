package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical 践踏分派：{@code aqz.onTrampledBy:1143-1144}（基类空实现）的两个覆写——
 * {@code aon.onTrampledBy:197-220}（草方块：tramplings）与 {@code BlockPlant.onTrampledBy:72-75}（植物：销毁）。
 *
 * <p>调用点：{@code EntityLivestock.c():253-270}——成年家畜每移动到一个新方块，对**脚下方块**调用
 * {@code block.onTrampledBy}（不分方块类型）。故此处按实际方块分派（草方块→{@link MiteGrass}；
 * 植物→{@link MiteGrass#tramplePlant}；其它→无操作，等价于 canonical 基类空方法）。
 */
public final class MiteTrampling {
	private MiteTrampling() {
	}

	public static void onTrampledBy(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
		if (state.is(Blocks.GRASS_BLOCK)) {
			MiteGrass.onTrampledBy(level, pos, state, entity);
		} else if (state.getBlock() instanceof VegetationBlock) {
			MiteGrass.tramplePlant(level, pos, state, entity);
		}
	}
}
