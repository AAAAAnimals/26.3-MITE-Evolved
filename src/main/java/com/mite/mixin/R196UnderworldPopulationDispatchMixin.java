package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteUnderworldChunkGenerator;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.GeneratingChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/** Releases the provider RNG turn only after the TERRAIN holder future has been published. */
@Mixin(GenerationChunkHolder.class)
public abstract class R196UnderworldPopulationDispatchMixin {
	@ModifyReturnValue(method = "applyStep", at = @At("RETURN"))
	private CompletableFuture<ChunkResult<ChunkAccess>> mite$releaseAfterTerrainPublication(
			CompletableFuture<ChunkResult<ChunkAccess>> original, ChunkStep step, GeneratingChunkMap generatingMap,
			StaticCache2D<GenerationChunkHolder> cache) {
		if ((step.targetStatus() != ChunkStatus.EMPTY && step.targetStatus() != ChunkStatus.TERRAIN)
				|| !(generatingMap instanceof ChunkMap chunkMap)) return original;
		ServerLevel level = ((ChunkMapAccessor) (Object) chunkMap).mite$level();
		if (!(level.getChunkSource().getGenerator() instanceof MiteUnderworldChunkGenerator generator)) return original;
		GenerationChunkHolder self = (GenerationChunkHolder) (Object) this;
		MiteUnderworldChunkGenerator.PublicationContext context = generator.takePopulationPublication(self, step.targetStatus());
		if (context == null) return original; // No acquired ChunkMap step: never steal another arrival's ticket.
		return original.whenComplete((result, failure) -> {
			Throwable problem = failure;
			if (problem == null && (result == null || result.orElse(null) == null))
				problem = new IllegalStateException("Underworld publication completed without a ChunkAccess");
			generator.finishPopulationPublication(context, self, problem);
		});
	}
}
