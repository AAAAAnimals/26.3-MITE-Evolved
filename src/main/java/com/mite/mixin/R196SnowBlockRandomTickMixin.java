package com.mite.mixin;

import net.minecraft.references.BlockItemId;
import net.minecraft.references.BlockItemIds;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Restores aqm.<init>:4-6 b(true) before the snow block and its states are created. */
@Mixin(Blocks.class)
public abstract class R196SnowBlockRandomTickMixin {
    @Inject(method = "register(Lnet/minecraft/references/BlockItemId;Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)Lnet/minecraft/world/level/block/Block;",
            at = @At("HEAD"))
    private static void mite$r196SnowRandomTicks(BlockItemId id, BlockBehaviour.Properties properties,
                                                CallbackInfoReturnable<Block> cir) {
        // Do not read Blocks.SNOW_BLOCK while Blocks itself is being initialized.
        if (id == BlockItemIds.SNOW_BLOCK) {
            properties.randomTicks();
        }
    }
}
