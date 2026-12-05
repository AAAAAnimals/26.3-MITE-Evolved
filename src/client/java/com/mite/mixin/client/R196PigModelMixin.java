package com.mite.mixin.client;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.animal.pig.PigModel;
import net.minecraft.client.model.animal.pig.BabyPigModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** bbo:13-14, bbt:13-31, bbr:6-9: unmirrored legs and the original 64x32 UV atlas. */
@Mixin(PigModel.class)
public abstract class R196PigModelMixin {
    @Inject(method = "createBodyLayer", at = @At("HEAD"), cancellable = true)
    private static void mite$legacyPig(CubeDeformation deformation, CallbackInfoReturnable<LayerDefinition> cir) {
        MeshDefinition mesh = QuadrupedModel.createBodyMesh(6, false, false, deformation);
        mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -4, -8, 8, 8, 8, deformation)
                .texOffs(16, 16).addBox(-2, 0, -9, 4, 3, 1, deformation),
                PartPose.offset(0, 12, -6));
        cir.setReturnValue(LayerDefinition.create(mesh, 64, 32));
    }

    @Mixin(BabyPigModel.class)
    public static abstract class Baby {
        @Inject(method = "createBodyLayer", at = @At("HEAD"), cancellable = true)
        private static void mite$legacyBabyPig(CubeDeformation deformation, CallbackInfoReturnable<LayerDefinition> cir) {
            // bbt:37-51: head +(0,4,4), body/legs half scale after +(0,24,0).
            cir.setReturnValue(PigModel.createBodyLayer(deformation).apply(PigModel.BABY_TRANSFORMER));
        }
    }
}
