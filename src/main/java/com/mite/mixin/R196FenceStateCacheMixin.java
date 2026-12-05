package com.mite.mixin;

import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aoh/aqz: fence height depends on the entity; the empty-context cache cannot cull its upper half. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class R196FenceStateCacheMixin {
    @Inject(method = "hasLargeCollisionShape", at = @At("HEAD"), cancellable = true)
    private void mite$includeContextDependentFenceBounds(CallbackInfoReturnable<Boolean> cir) {
        if (((BlockBehaviour.BlockStateBase)(Object)this).getBlock() instanceof FenceBlock) {
            cir.setReturnValue(true);
        }
    }
}
