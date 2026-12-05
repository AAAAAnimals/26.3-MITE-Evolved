package com.mite.mixin;

import com.mite.content.MiteBlockDamageSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** nb:241-246: transient payload only; it never changes DamageSource.damageSourcePosition. */
@Mixin(DamageSource.class)
public abstract class R196BlockDamageSourceMixin implements MiteBlockDamageSource {
    @Unique private Level mite$blockWorld;
    @Unique private BlockPos mite$blockPos = BlockPos.ZERO;
    @Unique private int mite$blockMetadata;

    @Override public void mite$setBlock(Level world, BlockPos pos, int metadata) {
        this.mite$blockWorld = world;
        this.mite$blockPos = pos.immutable();
        this.mite$blockMetadata = metadata;
    }
    @Override public Level mite$getBlockWorld() { return this.mite$blockWorld; }
    @Override public BlockPos mite$getBlockPos() { return this.mite$blockPos; }
    @Override public int mite$getBlockMetadata() { return this.mite$blockMetadata; }
}
