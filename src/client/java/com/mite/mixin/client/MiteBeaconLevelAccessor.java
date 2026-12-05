package com.mite.mixin.client;

import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the beacon pyramid level (R196 {@code arw.v_()} = 0..4). */
@Mixin(BeaconBlockEntity.class)
public interface MiteBeaconLevelAccessor {
    @Accessor("levels")
    int mite$levels();
}
