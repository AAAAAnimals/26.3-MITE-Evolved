package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * canonical {@code api.incrementSpawnsKilled (api.java:24-31)}: the kill count is the spawner block's metadata
 * (0..15, persisted). 26.3 port: persistent attachment {@link MiteAttachments#SPAWNS_KILLED} on the spawner block
 * entity (F6-06: was an in-memory WeakHashMap reset on reload).
 */
public final class MiteSpawnBlockLifetime {
	public static final int MAX_SPAWNS_KILLED = 15;

	private MiteSpawnBlockLifetime() {
	}

	private static BlockEntity spawner(ServerLevel level, BlockPos pos) {
		if (!level.getBlockState(pos).is(Blocks.SPAWNER)) {
			return null;
		}
		return level.getBlockEntity(pos);
	}

	public static void incrementSpawnsKilled(ServerLevel level, BlockPos pos) {
		BlockEntity be = spawner(level, pos);
		if (be == null) {
			return; // api.java:25
		}
		int count = be.getAttachedOrElse(MiteAttachments.SPAWNS_KILLED, 0);
		if (count >= MAX_SPAWNS_KILLED) {
			return; // api.java:27
		}
		be.setAttached(MiteAttachments.SPAWNS_KILLED, count + 1);
		be.setChanged();
	}

	public static int spawnsKilled(ServerLevel level, BlockPos pos) {
		BlockEntity be = spawner(level, pos);
		return be == null ? 0 : be.getAttachedOrElse(MiteAttachments.SPAWNS_KILLED, 0);
	}

	public static boolean isExhausted(ServerLevel level, BlockPos pos) {
		return spawnsKilled(level, pos) >= MAX_SPAWNS_KILLED;
	}

	/** Block entity removal discards the attachment with it; kept for callers. */
	public static void forget(ServerLevel level, BlockPos pos) {
	}

	public static int trackedPositions(ServerLevel level) {
		return 0;
	}
}