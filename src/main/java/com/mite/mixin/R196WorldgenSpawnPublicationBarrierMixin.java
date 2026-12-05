package com.mite.mixin;

import java.util.function.UnaryOperator;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Wait for every SPAWN window that can write into a ProtoChunk before its FULL entity-list snapshot. */
@Mixin(ChunkPyramid.class)
public abstract class R196WorldgenSpawnPublicationBarrierMixin {
    @ModifyArg(
            method = "<clinit>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/status/ChunkPyramid$Builder;step(Lnet/minecraft/world/level/chunk/status/ChunkStatus;Ljava/util/function/UnaryOperator;)Lnet/minecraft/world/level/chunk/status/ChunkPyramid$Builder;",
                    ordinal = 9),
            index = 1)
    private static UnaryOperator<ChunkStep.Builder> mite$requireNeighborSpawnsBeforeFull(
            UnaryOperator<ChunkStep.Builder> original) {
        return builder -> original.apply(builder).addRequirement(ChunkStatus.SPAWN, 1);
    }
}
