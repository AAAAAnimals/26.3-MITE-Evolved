package com.mite.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mite.client.MiteFirstPersonItemTransform;
import com.mite.content.MiteCarrotOnAStickItem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * R196 bfj:304-340,376-389: the complete idle/attack chain for held icons.
 * Modern currentSwing is null at rest: applying only swingArm loses the permanent Y45.
 * This branch also avoids modern STAB/WHACK dispatch for R196 icons.
 * Map, blocks, active item use and left-arm extensions keep their existing paths.
 */
@Mixin(targets = "net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer")
public class R196ItemSwingTransformMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196HeldIcon(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state,
		float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack,
		float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		var avatar = player.avatarRenderState;
		if (avatar == null || state.isScoping || hand != InteractionHand.MAIN_HAND
			|| avatar.mainArm != HumanoidArm.RIGHT || stack.isEmpty()
			|| stack.has(DataComponents.MAP_ID) || stack.getItem() instanceof BlockItem
			|| stack.is(Items.CROSSBOW) || avatar.isAutoSpinAttack
			|| (avatar.isUsingItem && state.useItemRemainingTicks > 0 && avatar.useItemHand == hand)
			|| state.mainHandRenderState.isEmpty() || state.mainHandRenderState.usesBlockLight()) {
			return;
		}

		pose.pushPose();
		boolean rod = stack.getItem() instanceof FishingRodItem
			|| stack.getItem() instanceof MiteCarrotOnAStickItem || stack.is(Items.CARROT_ON_A_STICK);
		MiteFirstPersonItemTransform.Saved saved = MiteFirstPersonItemTransform.begin(rod);
		try {
			MiteFirstPersonItemTransform.applyArmTransform(pose.last(), attack, inverseArmHeight);
			state.mainHandRenderState.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
		} finally {
			MiteFirstPersonItemTransform.end(saved);
			pose.popPose();
		}
		ci.cancel();
	}
}
