package com.mite.mixin.client;

import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 bgw renderer thresholds and fixed render RNG seed (bgw:17-20,25-40,61-68).
 * This only changes client-side item-cluster extraction; stack contents and server physics are untouched.
 */
@Mixin(ItemClusterRenderState.class)
public abstract class R196ItemClusterRenderStateMixin {
    @Inject(method = "getRenderedAmount", at = @At("HEAD"), cancellable = true)
    private static void mite$r196RenderedAmount(int stackCount, CallbackInfoReturnable<Integer> cir) {
        int amount;
        if (stackCount <= 1) {
            amount = 1;
        } else if (stackCount <= 5) {
            amount = 2;
        } else if (stackCount <= 20) {
            amount = 3;
        } else if (stackCount <= 40) {
            amount = 4;
        } else {
            amount = 5;
        }
        cir.setReturnValue(amount);
    }

    @Inject(method = "getSeedForItemStack", at = @At("HEAD"), cancellable = true)
    private static void mite$r196RenderSeed(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(187);
    }
}
