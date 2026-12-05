package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarrotBlock;
import net.minecraft.world.level.block.PotatoBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ani/apt inherit anr:13-14 unchanged; modern root crops override CropBlock.getShape. */
@Mixin({CarrotBlock.class, PotatoBlock.class})
public abstract class R196RootCropGeometryMixin {
    @Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
    private void mite$canonicalCropBounds(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(Block.box(0, 0, 0, 16, 4, 16));
    }
}
