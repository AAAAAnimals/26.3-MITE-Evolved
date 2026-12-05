package com.mite.mixin;

import com.mite.food.MiteFoodApplication;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 进食时按 MITE 数值填充饱食/营养/胰岛素/三类营养素。**仅服务端**（Astra r43：原无服务端守卫，客户端事件9可误触）。
 * 数值应用集中到 {@link MiteFoodApplication}，与古金属牛奶桶完成路径共用。
 */
@Mixin(FoodProperties.class)
public class FoodPropertiesMixin {
	@Inject(method = "onConsume", at = @At("HEAD"), cancellable = true)
	private void mite$applyMiteFood(
			Level level, LivingEntity user, ItemStack stack, Consumable consumable, CallbackInfo ci
	) {
		if (!(user instanceof Player player)
				|| com.mite.food.MiteFoodValues.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())) == null) {
			return;
		}
		ci.cancel();
		if (level.isClientSide()) return;
		MiteFoodApplication.apply(player, stack); // completed above: suppress modern extra consume sound/RNG and duplicate burp.
		// R196 xm:27-31：蛋食完（onItemUseFinish）→ 授予 kp.eggs（kp:47 id 101）。端口蛋 = 原版 minecraft:egg。
		if (stack.is(net.minecraft.world.item.Items.EGG)
				&& player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			com.mite.content.MiteAchievementGrant.grant(serverPlayer,
					com.mite.content.MiteAchievement.byStatId(com.mite.content.MiteAchievement.STAT_ID_BASE + 101));
		}
	}
}
