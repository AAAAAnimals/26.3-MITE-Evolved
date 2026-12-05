package com.mite.content;

import net.minecraft.server.level.ServerLevel;

import java.util.Random;

/**
 * Minimal {@link MiteStructureWorld} for {@code agn/ago/ain}.  R196 Nether
 * fortress qualification does not consult overworld biome/day/village data;
 * those unrelated queries fail explicitly instead of receiving invented values.
 */
public final class MiteNetherStructureWorld implements MiteStructureWorld {
	private final ServerLevel level;
	private final String worldId;

	public MiteNetherStructureWorld(ServerLevel level) {
		this.level = level;
		this.worldId = level.dimension().toString() + "@" + level.getSeed();
	}

	public ServerLevel level() { return level; }

	@Override public long worldSeed() { return level.getSeed(); }
	@Override public String worldId() { return worldId; }
	@Override public int biomeIdAt(int blockX, int blockZ) { throw irrelevant("biomeIdAt"); }
	@Override public int dayOfWorld() { throw irrelevant("dayOfWorld"); }
	@Override public int villageConditions() { throw irrelevant("villageConditions"); }
	@Override public boolean isInTournamentMode() { throw irrelevant("isInTournamentMode"); }
	@Override public int spawnX() { throw irrelevant("spawnX"); }
	@Override public int spawnZ() { throw irrelevant("spawnZ"); }
	@Override public boolean canHaveMineshafts(int biomeId) { throw irrelevant("canHaveMineshafts"); }
	@Override public boolean areBiomesViable(int blockX, int blockZ, int radius, int[] biomeIds) { throw irrelevant("areBiomesViable"); }
	@Override public int[] findStrongholdBiome(int blockX, int blockZ, int radius, int[] biomeIds, Random random) { throw irrelevant("findStrongholdBiome"); }

	private UnsupportedOperationException irrelevant(String method) {
		return new UnsupportedOperationException("R196 Nether fortress does not use MiteStructureWorld." + method);
	}
}
