package com.mite.mixin.client;

import com.mite.content.MiteEntityIdentity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.AbstractSkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.BowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 tr.bT:244-253 按 wp 弓类识别；现代弓姿与持弓状态须同样接受 BowItem 子类。 */
@Mixin(AbstractSkeletonRenderer.class)
public abstract class R196SkeletonBowPoseMixin {
	@Inject(method = "getArmPose(Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196BowArmPose(AbstractSkeleton entity, HumanoidArm arm,
			CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
		if (MiteEntityIdentity.isR196Tr(entity) && entity.getMainArm() == arm && entity.isAggressive()
				&& entity.getMainHandItem().getItem() instanceof BowItem) {
			cir.setReturnValue(HumanoidModel.ArmPose.BOW_AND_ARROW);
		}
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;F)V",
			at = @At("TAIL"))
	private void mite$r196HoldingBow(AbstractSkeleton entity, SkeletonRenderState state, float partialTicks, CallbackInfo ci) {
		if (state instanceof com.mite.client.MiteWitherSkeletonState wither) {
			wither.mite$setWitherType(MiteEntityIdentity.isR196Tr(entity)
					&& entity instanceof com.mite.content.MiteSkeletonTypeHolder holder && holder.mite$getSkeletonType() == 1);
		}
		if (MiteEntityIdentity.isR196Tr(entity)) {
			// SkeletonModel:101 否则仍会用近战双臂姿势覆盖上述 BOW_AND_ARROW。
			state.isHoldingBow = entity.getMainHandItem().getItem() instanceof BowItem;
			// bbz delegates to bcm:18-30, which raises the arms even without a target.
			// This render-state flag only gates the host model's arm animation.
			if (!state.isHoldingBow) {
				state.isAggressive = true;
			}
		}
	}
}
