package com.mite.content;

/**
 * Immediate provider dispatch, transcribed from R196 adr.a(ado,ado,int,int):1522-1549
 * and jr.a(ado,int,int):148-155. The backend owns resident chunks and their durable
 * population flag. This class neither queues population nor snapshots randomness.
 *
 * <p>Call only under the provider's world-generation lock, immediately after a
 * generated OR loaded chunk is inserted (jr.c:85-91). Backend population must
 * execute synchronously, including any reentrant chunk acquisition. Do not batch
 * ready candidates: a preceding population can change residency and readiness.
 */
public final class MiteUnderworldPopulationDispatcher {
    private MiteUnderworldPopulationDispatcher() {}

    public interface Access {
        boolean hasChunk(int x, int z);
        boolean isPopulated(int x, int z);
        void markPopulated(int x, int z);
        void populate(int x, int z);
        /** jr:154, only after the population callback returns successfully. */
        void populationFinished(int x, int z);
    }

    public static void onChunkAvailable(Access access, int x, int z) {
        // adr:1523-1525: current -> west -> north -> northwest.
        if (!access.isPopulated(x, z)
                && access.hasChunk(x + 1, z + 1)
                && access.hasChunk(x, z + 1)
                && access.hasChunk(x + 1, z)) {
            populate(access, x, z);
        }
        // Preserve even the repeated canonical residency probes and their order.
        if (access.hasChunk(x - 1, z)
                && !access.isPopulated(x - 1, z)
                && access.hasChunk(x - 1, z + 1)
                && access.hasChunk(x, z + 1)
                && access.hasChunk(x - 1, z + 1)) {
            populate(access, x - 1, z);
        }
        if (access.hasChunk(x, z - 1)
                && !access.isPopulated(x, z - 1)
                && access.hasChunk(x + 1, z - 1)
                && access.hasChunk(x + 1, z - 1)
                && access.hasChunk(x + 1, z)) {
            populate(access, x, z - 1);
        }
        if (access.hasChunk(x - 1, z - 1)
                && !access.isPopulated(x - 1, z - 1)
                && access.hasChunk(x, z - 1)
                && access.hasChunk(x - 1, z)) {
            populate(access, x - 1, z - 1);
        }
    }

    private static void populate(Access access, int x, int z) {
        // jr:149-154 checks again and sets k BEFORE callback, preventing recursive
        // population of the same chunk. Exceptions must not falsely finish it.
        if (!access.isPopulated(x, z)) {
            access.markPopulated(x, z);
            access.populate(x, z);
            access.populationFinished(x, z);
        }
    }
}
