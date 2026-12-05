package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteQuality;
import com.mite.content.MiteToolStats;

import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 品质 → 耐久倍率（{@code yc.getMaxDamage(EnumQuality):659-668}）：
 * {@code hasQuality() && quality != null && quality != average ? max(round(base * modifier), 1) : base}。
 *
 * <p>端口在 {@code ItemStack.getMaxDamage()} 上按品质组件的倍率缩放（未设置品质或平均品质 → 原值）。
 * <b>登记</b>：R196 另有 {@code item.hasQuality()} 门（仅工具/护甲/武器可带品质）；端口以「组件存在」为准。
 *
 * <p>另：R196 用**原版物品 id** 保留的铁/金/木基础工具与剪刀，其耐久由 MITE 重算
 * （{@code xj.getMultipliedDurability:38-40}）→ 先取 {@link MiteToolStats#vanillaBaseDurability} 的 R196 基数，再乘品质倍率。
 */
@Mixin(ItemStack.class)
public class R196QualityDurabilityMixin {
	@ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
	private int mite$qualityMaxDamage(int original) {
		ItemStack self = (ItemStack) (Object) this;
		int base = MiteToolStats.vanillaBaseDurability(self, original);
		MiteQuality quality = MiteQuality.of(self);

		if (quality == null || quality == MiteQuality.AVERAGE) {
			return base;
		}

		return Math.max(Math.round((float) base * quality.getDurabilityModifier()), 1);
	}
}
