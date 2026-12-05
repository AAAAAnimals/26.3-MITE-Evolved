package com.mite.mixin;

import com.mite.content.MiteToolBlocking;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 工具右键格挡 → 现代 {@code Item} 使用态：{@code xj.onItemRightClick:224-229}（右键进入使用）、
 * {@code xj.d_:220-222}（时长 72000）、{@code xj.getItemInUseAction:215-217}（动作 BLOCK）。
 * 仅对 MITE 工具生效（{@link MiteToolBlocking#isMiteTool}），其余物品走原版。
 */
@Mixin(Item.class)
public class ItemBlockingMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$startBlocking(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (MiteToolBlocking.canBlock(player.getItemInHand(hand))) {
			player.startUsingItem(hand);
			cir.setReturnValue(InteractionResult.CONSUME);
		}
	}

	@Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
	private void mite$blockUseDuration(ItemStack stack, LivingEntity user, CallbackInfoReturnable<Integer> cir) {
		if (MiteToolBlocking.isMiteTool(stack)) {
			cir.setReturnValue(MiteToolBlocking.USE_DURATION);
		}
	}

	@Inject(method = "getUseAnimation", at = @At("HEAD"), cancellable = true)
	private void mite$blockUseAnimation(ItemStack stack, CallbackInfoReturnable<ItemUseAnimation> cir) {
		if (MiteToolBlocking.isMiteTool(stack)) {
			cir.setReturnValue(ItemUseAnimation.BLOCK);
		}
	}
}
