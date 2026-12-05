package com.mite.mixin.client;

import com.mite.client.MiteWitherSkeletonState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 bhm.a(tr,float):24-28：bV()==1 时 glScalef(1.2F,1.2F,1.2F)。 */
@Mixin(LivingEntityRenderer.class)
public abstract class R196WitherSkeletonRenderMixin {
	@Inject(method = "scale", at = @At("HEAD"))
	private void mite$witherScale(LivingEntityRenderState state, PoseStack poseStack, CallbackInfo ci) {
		if (state instanceof MiteWitherSkeletonState holder && holder.mite$isWitherType()) {
			poseStack.scale(1.2F, 1.2F, 1.2F);
		}
	}
}