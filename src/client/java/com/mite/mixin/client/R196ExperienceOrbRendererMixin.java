package com.mite.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.ExperienceOrbRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Removes the modern XP-orb billboard's extra +0.1 Y translation (R196 bgn). */
@Mixin(ExperienceOrbRenderer.class)
public abstract class R196ExperienceOrbRendererMixin {
    @Redirect(
            method = "submit",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void mite$removeModernYOffset(PoseStack poseStack, float x, float y, float z) {
        poseStack.translate(x, 0.0F, z);
    }
}
