package com.mite.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Preserve the R196 three-tick pickup flight; refresh modern packed light at its rendered position. */
@Mixin(targets = "net.minecraft.client.particle.ItemPickupParticleGroup$State")
public abstract class R196ItemPickupLightMixin {
    @Redirect(method = "submit", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/state/level/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private void mite$flightLight(EntityRenderDispatcher dispatcher, EntityRenderState state,
            CameraRenderState camera, double x, double y, double z, PoseStack poses, SubmitNodeCollector collector) {
        var level = Minecraft.getInstance().level;
        if (level != null && state instanceof ItemEntityRenderState) {
            BlockPos pos = BlockPos.containing(x + camera.pos.x, y + camera.pos.y, z + camera.pos.z);
            state.lightCoords = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, pos),
                    level.getBrightness(LightLayer.SKY, pos));
        }
        dispatcher.submit(state, camera, x, y, z, poses, collector);
    }
}
