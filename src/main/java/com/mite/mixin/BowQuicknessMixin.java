package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteBows;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 Quickness 附魔缩短满蓄力时间：{@code wp.getTicksForMaxPull:24-26}
 * {@code 20 - aaw.getEnchantmentLevelFractionOfInteger(aau.quickness, item_stack, 10)}；
 * {@code getFractionPulled:32-34} {@code min(ticksPulled / maxPull, 1)}；
 * 曲线 {@code (f²+2f)/3}（{@code wp.a:49}）。{@code quickness} 满级 {@code getNumLevels()=5}，
 * 故 {@code getEnchantmentLevelFractionOfInteger = round(10 × level/5) = 2×level}，maxPull = 20 − 2×level。
 *
 * <p>现代 {@code BowItem.getPowerForTime(timeHeld)} 用固定 20；此处以 {@code @ModifyExpressionValue}
 * 替换其返回值（无 quickness 时等价原值）。
 */
@Mixin(BowItem.class)
public class BowQuicknessMixin {
	@ModifyExpressionValue(method = "releaseUsing", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
	private float mite$quicknessMaxPull(float original, ItemStack itemStack, Level level, LivingEntity entity,
			int remainingTime) {
		int maxPull = MiteBows.ticksForMaxPull(itemStack);
		int ticksPulled = ((BowItem) (Object) this).getUseDuration(itemStack, entity) - remainingTime;
		float fraction = Math.min((float) ticksPulled / maxPull, 1.0F);
		return (fraction * fraction + fraction * 2.0F) / 3.0F;
	}
}
