package com.mite.content;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** ang.getMaxHeight + RNG.init; reuse the port's source-faithful table initialization. */
public final class MiteCactusGrowth {
	private static final Map<MinecraftServer, MiteRngTables> TABLES = new WeakHashMap<>();
	private MiteCactusGrowth() {}
	public static synchronized int maxHeight(ServerLevel level, int x, int sandY, int z) {
		MiteRngTables table = TABLES.computeIfAbsent(level.getServer(),
				server -> new MiteRngTables(server.overworld().getSeed()));
		return table.intMax[(x + sandY * 501 + z * 9043) & 32767] % 3 + 1;
	}
}
