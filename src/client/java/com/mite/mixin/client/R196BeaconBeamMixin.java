package com.mite.mixin.client;

import com.mite.client.render.MiteBeaconBeam;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the modern beacon beam (height 2048, distance based thickening, section colouring,
 * 40 tick animation, glow radius 0.25) with R196 {@code biu.java:6-94}.
 */
@Mixin(BeaconRenderer.class)
public abstract class R196BeaconBeamMixin {
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void mite$submitCanonicalBeam(BeaconRenderState state, PoseStack poseStack,
                                          SubmitNodeCollector collector, CameraRenderState camera,
                                          CallbackInfo ci) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(state.blockPos);
        if (!(blockEntity instanceof BeaconBlockEntity beacon)) {
            return;
        }
        int levels = ((MiteBeaconLevelAccessor) beacon).mite$levels();
        long gameTime = level.getGameTime();
        float partial = state.animationTime - (float) Math.floorMod(gameTime, 40);
        MiteBeaconBeam.render(state, poseStack, collector, levels, gameTime + partial);
        ci.cancel();
    }
}
