package com.mite.mixin;

import com.mite.content.MiteEnchantDisplayContext;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * 为 {@link R196EnchantNameOverrideMixin} 提供「当前正在生成 tooltip 的物品栈」上下文：R196 的附魔名
 * （{@code Cleaving}/{@code Slaying}）依赖**持有物品**（{@code EnchantmentPiercing.java:6-9}、
 * {@code aar.java:6-9}），而现代 {@code Enchantment.getFullname} 只有附魔与等级。
 */
@Mixin(ItemStack.class)
public abstract class R196EnchantNameMixin {
	@Inject(method = "addDetailsToTooltip", at = @At("HEAD"))
	private void mite$enterTooltip(Item.TooltipContext context, TooltipDisplay display,
			net.minecraft.world.entity.player.Player player, TooltipFlag flag, Consumer<Component> builder,
			CallbackInfo ci) {
		MiteEnchantDisplayContext.enter((ItemStack) (Object) this);
	}

	@Inject(method = "addDetailsToTooltip", at = @At("RETURN"))
	private void mite$exitTooltip(Item.TooltipContext context, TooltipDisplay display,
			net.minecraft.world.entity.player.Player player, TooltipFlag flag, Consumer<Component> builder,
			CallbackInfo ci) {
		MiteEnchantDisplayContext.exit();
	}
}
