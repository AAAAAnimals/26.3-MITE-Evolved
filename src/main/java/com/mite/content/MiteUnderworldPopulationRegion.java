package com.mite.content;

import com.mite.mixin.ImposterProtoChunkAccessor;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStep;

/** Worldgen view that exposes only R196-resident terrain chunks and preserves host POI/BE handling. */
public final class MiteUnderworldPopulationRegion extends WorldGenRegion {
	private final StaticCache2D<GenerationChunkHolder> residentHolders;
	private final ChunkAccess unpublishedCenter;
	private final ChunkPos centerPos;
	private final ChunkAccess arrivingChunk;
	private final ChunkPos arrivingPos;

	public MiteUnderworldPopulationRegion(ServerLevel level, StaticCache2D<GenerationChunkHolder> cache,
			ChunkStep step, ChunkAccess center, ChunkAccess arrivingChunk) {
		super(level, cache, step, center);
		this.residentHolders = cache;
		this.unpublishedCenter = center;
		this.centerPos = center.getPos();
		this.arrivingChunk = arrivingChunk;
		this.arrivingPos = arrivingChunk.getPos();
	}

	public boolean hasCanonicalTerrainChunk(int chunkX, int chunkZ) {
		return this.canonicalTerrainChunk(chunkX, chunkZ) != null;
	}

	private ChunkAccess canonicalTerrainChunk(int chunkX, int chunkZ) {
		if (this.centerPos.x() == chunkX && this.centerPos.z() == chunkZ) {
			return this.terrainReady(this.unpublishedCenter);
		}
		if (this.arrivingPos.x() == chunkX && this.arrivingPos.z() == chunkZ) {
			return this.terrainReady(this.arrivingChunk);
		}
		if (!this.getLevel().getServer().isSameThread()) return null;
		// 同一次 population 内对同一邻区块的反复查询（getBlockState → unavailable + super.getChunk 各查一次）
		// 只缓存**已就绪**结果：区块状态只会前进，已就绪的不会失效；未就绪的不缓存（工作线程可能随时完成）。
		long key = ChunkPos.pack(chunkX, chunkZ);
		if (this.lastResident != null && this.lastResidentKey == key) return this.lastResident;
		ChunkAccess found = null;
		if (this.residentHolders.contains(chunkX, chunkZ)) {
			found = this.terrainFromHolder(this.residentHolders.get(chunkX, chunkZ));
		}
		if (found == null) {
			GenerationChunkHolder holder = this.getLevel().getChunkSource().chunkMap.getUpdatingChunkIfPresent(key);
			found = holder == null ? null : this.terrainFromHolder(holder);
		}
		if (found != null) {
			this.lastResidentKey = key;
			this.lastResident = found;
		}
		return found;
	}

	private long lastResidentKey;
	private ChunkAccess lastResident;

	private ChunkAccess terrainFromHolder(GenerationChunkHolder holder) {
		ChunkAccess chunk = holder.getChunkIfPresentUnchecked(net.minecraft.world.level.chunk.status.ChunkStatus.TERRAIN);
		if (chunk == null) chunk = holder.getChunkIfPresentUnchecked(net.minecraft.world.level.chunk.status.ChunkStatus.EMPTY);
		return this.terrainReady(chunk);
	}

	private ChunkAccess terrainReady(ChunkAccess chunk) {
		if (chunk == null || chunk.getPersistedStatus().isBefore(net.minecraft.world.level.chunk.status.ChunkStatus.TERRAIN)) {
			return null;
		}
		return chunk instanceof ImposterProtoChunk imposter
				? ((ImposterProtoChunkAccessor) imposter).mite$wrapped() : chunk;
	}

	@Override
	public boolean ensureCanWrite(net.minecraft.core.BlockPos pos) {
		int chunkX = pos.getX() >> 4;
		int chunkZ = pos.getZ() >> 4;
		if (this.centerPos.getChessboardDistance(chunkX, chunkZ) <= 1) return super.ensureCanWrite(pos);
		return this.getLevel().getServer().isSameThread()
				&& !this.getLevel().isOutsideBuildHeight(pos)
				&& this.canonicalTerrainChunk(chunkX, chunkZ) != null;
	}

	@Override
	public boolean setBlock(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
			int updateFlags, int updateLimit) {
		if (!this.getLevel().getServer().isSameThread()) {
			throw new IllegalStateException("Underworld population writes require the server owner thread");
		}
		if (!this.ensureCanWrite(pos)) return false;
		ChunkAccess chunk = this.getChunk(pos);
		if (!(chunk instanceof net.minecraft.world.level.chunk.LevelChunk)) {
			return super.setBlock(pos, state, updateFlags, updateLimit);
		}
		// LevelChunk already creates/registers its BE and ticker; WorldGenRegion would create it twice.
		net.minecraft.world.level.block.state.BlockState oldState = chunk.setBlockState(pos, state, updateFlags);
		if (oldState != null) this.getLevel().updatePOIOnBlockStateChange(pos, oldState, state);
		if ((updateFlags & 16) == 0) {
			net.minecraft.core.BlockPos postProcessPos = state.getPostProcessPos(this, pos);
			if (postProcessPos != null) this.getChunk(postProcessPos).markPosForPostProcessing(postProcessPos);
		}
		return true;
	}

	/**
	 * R196 would synchronously load a neighbour that is not resident; here that chunk cannot be
	 * requested from inside generation (host throws "Requested chunk unavailable during world
	 * generation", 2026-11-11 crash via MiteGiantMushroom.tryPlace). Known deviation: an
	 * unavailable cell reads as BEDROCK (blocks feature space checks; writes there already fail).
	 */
	private boolean unavailable(net.minecraft.core.BlockPos pos) {
		int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
		if (this.canonicalTerrainChunk(chunkX, chunkZ) != null) return false;
		return !super.hasChunk(chunkX, chunkZ);
	}

	@Override
	public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos pos) {
		if (this.unavailable(pos)) return net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState();
		try {
			return super.getBlockState(pos);
		} catch (net.minecraft.ReportedException unavailable) {
			return net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState();
		}
	}

	@Override
	public net.minecraft.world.level.material.FluidState getFluidState(net.minecraft.core.BlockPos pos) {
		if (this.unavailable(pos)) return net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState();
		try {
			return super.getFluidState(pos);
		} catch (net.minecraft.ReportedException unavailable) {
			return net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState();
		}
	}

	@Override
	public ChunkAccess getChunk(int chunkX, int chunkZ, net.minecraft.world.level.chunk.status.ChunkStatus targetStatus,
			boolean loadOrGenerate) {
		if (targetStatus.isOrBefore(net.minecraft.world.level.chunk.status.ChunkStatus.TERRAIN)) {
			ChunkAccess terrain = this.canonicalTerrainChunk(chunkX, chunkZ);
			if (terrain != null) return terrain;
		}
		ChunkAccess chunk = super.getChunk(chunkX, chunkZ, targetStatus, loadOrGenerate);
		return chunk instanceof ImposterProtoChunk imposter
				? ((ImposterProtoChunkAccessor) imposter).mite$wrapped()
				: chunk;
	}
}
