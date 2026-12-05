package com.mite.mixin.client;

import com.mite.mixin.R196ItemFrameRotationAccessMixin;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A494: canonical bgv.c consumes each od.i() step as 90 degrees (bgv:77).
 * The modern non-map consumer uses rotation * 360 / 8; encode each of our
 * four authoritative states as two render-only eighth-turns. Do not mutate
 * entity data. The old model offsets/world-axis sign are not claimed here.
 */
@Mixin(ItemFrameRenderer.class)
public abstract class R196ItemFrameRotationRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
            at = @At("TAIL"), require = 1, allow = 1
    )
    private void mite$r196QuarterTurnRenderState(ItemFrame entity, ItemFrameRenderState state,
            float partialTicks, CallbackInfo ci) {
        if (entity.getType() == EntityTypes.ITEM_FRAME
                && entity.getDirection().getAxis().isHorizontal()
                && !((R196ItemFrameRotationAccessMixin) entity).mite$r196RotationIsFixed()
                && !entity.hasFramedMap()) {
            state.rotation *= 2;
        }
    }
}
