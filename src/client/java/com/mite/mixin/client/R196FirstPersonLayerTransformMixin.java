package com.mite.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.client.MiteFirstPersonItemTransform;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.resources.model.cuboid.ItemTransform;

/**
 * Replace only the generated-icon display transform during the scoped R196 path.
 * Do not cancel applyTransform: its following localTransform must still be applied.
 * usesBlockLight excludes block models; NO_TRANSFORM is NOT a model-type test.
 */
@Mixin(targets = "net.minecraft.client.renderer.item.ItemStackRenderState$LayerRenderState")
public abstract class R196FirstPersonLayerTransformMixin {
	@Shadow
	private boolean usesBlockLight;

	@WrapOperation(
		method = "applyTransform",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/cuboid/ItemTransform;apply(ZLcom/mojang/blaze3d/vertex/PoseStack$Pose;)V")
	)
	private void mite$r196IconDisplay(ItemTransform transform, boolean leftHand, PoseStack.Pose pose, Operation<Void> original) {
		if (MiteFirstPersonItemTransform.active() && !this.usesBlockLight) {
			MiteFirstPersonItemTransform.applyIconTransform(pose);
		} else {
			original.call(transform, leftHand, pose);
		}
	}
}
