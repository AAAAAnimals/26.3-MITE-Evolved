package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** nb.setBlock:241-246: block coordinates and metadata are separate from knockback source position. */
public interface MiteBlockDamageSource {
    void mite$setBlock(Level world, BlockPos pos, int metadata);
    Level mite$getBlockWorld();
    BlockPos mite$getBlockPos();
    int mite$getBlockMetadata();
}
