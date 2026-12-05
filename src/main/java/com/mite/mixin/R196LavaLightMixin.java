package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** aqz:44-45 -> a(float):708-709: both lava IDs emit floor(15*.9F)=13. */
@Mixin(Blocks.class)
public abstract class R196LavaLightMixin {
    // The two liquid factories create water and lava before block-state light caches are built.
    @WrapOperation(method = "*", at = @At(value = "NEW", target = "net/minecraft/world/level/block/LiquidBlock"), require = 2)
    private static LiquidBlock mite$registeredLavaLight(FlowingFluid fluid, BlockBehaviour.Properties properties,
            Operation<LiquidBlock> original) {
        if (fluid == Fluids.LAVA) properties.lightLevel(state -> 13);
        return original.call(fluid, properties);
    }
}
