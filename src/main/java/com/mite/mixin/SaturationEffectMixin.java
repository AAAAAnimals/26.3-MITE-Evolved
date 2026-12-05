package com.mite.mixin;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodStats;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code ni.performEffect:91-94} 饱和效果（{@code ni.y = new nh(23, …, 16262179).b("potion.saturation")}）：
 * {@code addFoodValue(new xx(par2 + 1, par2 + 1, false, false, false))}。
 *
 * <p>5 参构造 = {@code xx(satiation, nutrition, has_protein, has_essential_fats, has_phytonutrients)}
 * （{@code xx.java:14-16} → 6 参 {@code sugar_content = 0}）⇒ 本效果 = **饱食 = 营养 = amplifier + 1**、
 * 无糖（{@code getInsulinResponse = 0}）、无营养标志（{@code addNutrients} 全 0）；
 * {@code yc.getSatiation:1224-1230} 在 {@code sugar_content <= 0} 时**原值返回**（不扣糖）。
 * 服务端门 {@code !q.I} 由 {@code applyEffectTick} 仅服务端执行天然满足。
 *
 * <p>现代 {@code SaturationMobEffect:13-16}（{@code extends InstantaneousMobEffect}）调
 * {@code player.getFoodData().eat(amplification + 1, 1.0F)}；而端口 {@code FoodDataMixin.tick:35-52} 每 tick
 * {@code ci.cancel()} 后用 {@code MiteFoodStats} 覆写原版镜像字段（{@code :45-46}）⇒ 该写入**被丢弃**、
 * R196 增益不生效。本 mixin 让效果直接落在 MITE 食物模型上（与 {@code HungerEffectMixin} 同法）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(targets = "net.minecraft.world.effect.SaturationMobEffect")
public class SaturationEffectMixin {
	@Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
	private void mite$saturationEffect(ServerLevel level, LivingEntity mob, int amplification,
			CallbackInfoReturnable<Boolean> cir) {
		if (mob instanceof Player player && player.getFoodData() instanceof MiteFoodData food) {
			MiteFoodStats stats = food.mite$stats();
			int limit = MiteFoodStats.nutritionLimitForPlayer(player);
			int value = amplification + 1;
			// ux.addFoodValue:16-23 → addSatiation(item.getSatiation(player)) + addNutrition(item.getNutrition())；
			// 糖=0/标志=false ⇒ 无 addInsulinResistance / addNutrients。
			stats.addSatiation(value, limit);
			stats.addNutrition(value, limit);
		}

		cir.setReturnValue(true);
	}
}
