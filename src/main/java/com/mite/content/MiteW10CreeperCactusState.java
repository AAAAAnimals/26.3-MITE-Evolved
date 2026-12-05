package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** tf.onEntityDamaged:133-140 transient conspicuous-cactus state. */
public interface MiteW10CreeperCactusState {
    int mite$cactusDamageTimer();
    void mite$onActualCactusDamage(ServerLevel level, BlockPos pos);
}
