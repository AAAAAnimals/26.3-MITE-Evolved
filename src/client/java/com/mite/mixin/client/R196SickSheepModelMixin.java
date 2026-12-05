package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.client.MiteSickLivestockModels;
import com.mite.client.MiteSickRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.sheep.SheepFurModel;
import net.minecraft.client.model.animal.sheep.SheepModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AgeableMobRenderer;
import net.minecraft.client.renderer.entity.layers.SheepWoolLayer;
import net.minecraft.client.renderer.entity.layers.SheepWoolUndercoatLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 bhk, bbv, bbu and bbt: the sick body and the ordinary wool use matching legacy geometry. */
@Mixin(AgeableMobRenderer.class)
public abstract class R196SickSheepModelMixin {
    @Unique private SheepModel mite$sickAdult;
    @Unique private SheepModel mite$sickBaby;

    @ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = {
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/AgeableMobRenderer;adultModel:Lnet/minecraft/client/model/EntityModel;"),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/AgeableMobRenderer;babyModel:Lnet/minecraft/client/model/EntityModel;")}, require = 2)
    private EntityModel<?> mite$sickSheepBody(EntityModel<?> original, LivingEntityRenderState state) {
        if (!(state instanceof SheepRenderState) || !((MiteSickRenderState) state).mite$isSick()) return original;
        if (state.isBaby) {
            if (mite$sickBaby == null) mite$sickBaby = MiteSickLivestockModels.sheep(true);
            return mite$sickBaby;
        }
        if (mite$sickAdult == null) mite$sickAdult = MiteSickLivestockModels.sheep(false);
        return mite$sickAdult;
    }

    @Mixin(SheepWoolLayer.class)
    public static abstract class Wool {
        @Unique private SheepFurModel mite$sickBabyFur;

        @ModifyExpressionValue(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/SheepRenderState;FF)V",
                at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/layers/SheepWoolLayer;babyModel:Lnet/minecraft/client/model/EntityModel;"), require = 1)
        private EntityModel<?> mite$sickSheepFur(EntityModel<?> original, PoseStack pose, SubmitNodeCollector collector, int light, SheepRenderState state) {
            if (!((MiteSickRenderState) state).mite$isSick()) return original;
            if (mite$sickBabyFur == null) mite$sickBabyFur = MiteSickLivestockModels.sheepFur(true);
            return mite$sickBabyFur;
        }

        @ModifyExpressionValue(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/SheepRenderState;FF)V", at = {
                @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/layers/SheepWoolLayer;SHEEP_WOOL_LOCATION:Lnet/minecraft/resources/Identifier;"),
                @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/layers/SheepWoolLayer;BABY_SHEEP_WOOL_LOCATION:Lnet/minecraft/resources/Identifier;")}, require = 2)
        private Identifier mite$sickSheepWoolTexture(Identifier original, PoseStack pose, SubmitNodeCollector collector, int light, SheepRenderState state) {
            return ((MiteSickRenderState) state).mite$isSick()
                    ? Identifier.fromNamespaceAndPath("mite", "textures/entity/sheep/sheep_fur.png") : original;
        }
    }

    @Mixin(SheepWoolUndercoatLayer.class)
    public static abstract class Undercoat {
        @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/SheepRenderState;FF)V",
                at = @At("HEAD"), cancellable = true)
        private void mite$noSickSheepUndercoat(PoseStack pose, SubmitNodeCollector collector, int light, SheepRenderState state,
                float yRot, float xRot, CallbackInfo ci) {
            if (((MiteSickRenderState) state).mite$isSick()) ci.cancel();
        }
    }
}
