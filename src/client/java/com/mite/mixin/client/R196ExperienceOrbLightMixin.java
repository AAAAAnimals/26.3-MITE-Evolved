package com.mite.mixin.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** oa:44-63: add 120 packed block-light units, cap 240, preserve sky. */
@Mixin(EntityRenderer.class)
public abstract class R196ExperienceOrbLightMixin {
    @Inject(method="getPackedLightCoords", at=@At("HEAD"), cancellable=true)
    private void mite$orbLight(Entity entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (!(entity instanceof ExperienceOrb)) return;
        BlockPos pos = BlockPos.containing(entity.getLightProbePosition(partialTick));
        int block = Math.min((entity.level().getBrightness(LightLayer.BLOCK, pos) << 4) + 120, 240);
        int sky = entity.level().getBrightness(LightLayer.SKY, pos) << 20;
        cir.setReturnValue(block | sky);
    }
}
