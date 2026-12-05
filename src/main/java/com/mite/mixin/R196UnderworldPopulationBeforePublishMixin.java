package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteUnderworldChunkGenerator;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/** Runs immediate R196 population before TERRAIN completion becomes visible to FEATURES waiters. */
@Mixin(ChunkMap.class)
public abstract class R196UnderworldPopulationBeforePublishMixin {
	@ModifyReturnValue(method = "applyStep", at = @At("RETURN"))
	private CompletableFuture<ChunkAccess> mite$populateBeforeTerrainPublication(
			CompletableFuture<ChunkAccess> original, GenerationChunkHolder holder, ChunkStep step,
			StaticCache2D<GenerationChunkHolder> cache) {
		if (step.targetStatus() != ChunkStatus.EMPTY && step.targetStatus() != ChunkStatus.TERRAIN) return original;
		ServerLevel level = ((ChunkMapAccessor) (Object) this).mite$level();
		if (!(level.getChunkSource().getGenerator() instanceof MiteUnderworldChunkGenerator generator)) return original;
		return generator.prepareTerrainPublication(original, holder, step.targetStatus(),
				level, (ChunkMap) (Object) this, cache);
	}
}
