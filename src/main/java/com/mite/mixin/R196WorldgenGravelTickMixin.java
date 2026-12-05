package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBlocks;
import com.mite.content.MiteR196PopulationReads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Replays R196 BlockFalling add/neighbor schedules omitted by WorldGenRegion writes. */
@Mixin(WorldGenRegion.class)
public abstract class R196WorldgenGravelTickMixin {
    // R196 abw:1285-1291 neighbor order.
    @Unique private static final Direction[] mite$neighborOrder = {
            Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH
    };

    @WrapOperation(method = "setBlock", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/ChunkAccess;setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;"), require = 1)
    private BlockState mite$scheduleGravityOnPopulation(ChunkAccess chunk, BlockPos pos, BlockState state,
            int flags, Operation<BlockState> original) {
        BlockState old = original.call(chunk, pos, state, flags);
        if (!MiteR196PopulationReads.active() || old == null || old == state || chunk.isOutsideBuildHeight(pos)) {
            return old;
        }
        WorldGenRegion region = (WorldGenRegion) (Object) this;
        // A real LevelChunk already runs onPlace; ImposterProtoChunk delegates to it.
        if (chunk instanceof ProtoChunk && !(chunk instanceof ImposterProtoChunk) && mite$usesFallingTick(state)) {
            region.scheduleTick(pos.immutable(), state.getBlock(), 2);
        }
        if ((flags & Block.UPDATE_NEIGHBORS) != 0) {
            for (Direction direction : mite$neighborOrder) {
                BlockPos neighbor = pos.relative(direction);
                if (region.isOutsideBuildHeight(neighbor) || !region.hasChunk(neighbor.getX() >> 4, neighbor.getZ() >> 4)) {
                    continue;
                }
                BlockState adjacent = region.getBlockState(neighbor);
                if (mite$usesFallingTick(adjacent)) {
                    region.scheduleTick(neighbor, adjacent.getBlock(), 2);
                }
            }
        }
        return old;
    }

    @Unique
    private static boolean mite$usesFallingTick(BlockState state) {
        // Sand and both gravel projections use BlockFalling.onNeighborBlockChange, unlike dirt and soul sand.
        return state.is(Blocks.SAND) || state.is(Blocks.GRAVEL) || state.is(MiteBlocks.NETHER_GRAVEL);
    }
}
