package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** ang:157-199, 203-206. The modern adapter persists the counter by sand position. */
public final class MiteCactusKillCount {
	private static final int MASK = 7;
	private MiteCactusKillCount() {}

	private static BlockPos sand(ServerLevel level, BlockPos cactus) {
		BlockPos p = cactus.below();
		while (level.getBlockState(p).is(Blocks.CACTUS)) p = p.below();
		// ang.getKillCount/tryIncrement/tryDecrement reject a sand coordinate below zero.
		return p.getY() >= 0 && level.getBlockState(p).is(Blocks.SAND) ? p : null;
	}

	public static int get(ServerLevel level, BlockPos cactus) {
		BlockPos p = sand(level, cactus);
		if (p == null) return 0;
		return level.getDataStorage().computeIfAbsent(MiteCactusKillData.TYPE).get(p);
	}

	public static void increment(ServerLevel level, BlockPos cactus) {
		BlockPos p = sand(level, cactus);
		if (p == null) return;
		MiteCactusKillData data = level.getDataStorage().computeIfAbsent(MiteCactusKillData.TYPE);
		int count = data.get(p);
		if (count < MASK) data.set(p, count + 1);
	}

	public static boolean decrement(ServerLevel level, BlockPos cactus) {
		BlockPos p = sand(level, cactus);
		if (p == null) return false;
		MiteCactusKillData data = level.getDataStorage().computeIfAbsent(MiteCactusKillData.TYPE);
		int count = data.get(p);
		if (count == 0) return false;
		data.set(p, count - 1);
		return true;
	}
}
