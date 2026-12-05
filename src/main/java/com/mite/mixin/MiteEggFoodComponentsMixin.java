package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 蛋是食物：{@code xm extends xx}（{@code xx} = ItemFood 基类，use duration 32）。
 * 端口蛋 = **原版** {@code minecraft:egg}（R196 id 344 = 原版）⇒ 给其组件补丁叠加
 * {@code FOOD}（营养 1 / 饱和 0；真实数值走 {@code MiteFoodValues}）与 {@code CONSUMABLE}
 * （{@code DEFAULT_FOOD}，EAT 动画；时长由 {@code FoodUseDurationMixin}=32 覆盖）。
 *
 * <p>手法与 {@code DataComponentInitializersMixin → MiteVanillaEnchantability.bind} 同源（在既有
 * Builder 上 {@code set}，只叠加该组件）；**独立 mixin 文件**以免改 A 在途文件。
 *
 * <p>未游戏验证。
 */
@Mixin(DataComponentInitializers.class)
public class MiteEggFoodComponentsMixin {
	@ModifyReturnValue(method = "runInitializers", at = @At("RETURN"))
	private Map<ResourceKey<?>, DataComponentMap.Builder> mite$eggIsFood(
			Map<ResourceKey<?>, DataComponentMap.Builder> original, HolderLookup.Provider context) {
		DataComponentMap.Builder egg = original.get(Items.EGG.builtInRegistryHolder().key());

		if (egg != null) {
			egg.set(DataComponents.FOOD, new FoodProperties.Builder().nutrition(1).saturationModifier(0.0F).build());
			egg.set(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD);
		}

		return original;
	}
}
