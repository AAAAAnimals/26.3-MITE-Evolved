package com.mite.mixin;

import com.mite.content.MiteEnchantData;
import com.mite.content.MiteEnchantments;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 耐久（unbreaking）附魔的逐点减免（{@code ye.java:268-283 tryDamageItem}）：
 *
 * <pre>
 * 269: if (this.g() &amp;&amp; damage &gt;= 1) {
 * 270:    float fraction_of_unbreaking = this.getEnchantmentLevelFraction(aau.t);   // level / maxLevel
 * 272:    Random random = new Random();                                            // 每次调用**新建**
 * 274:    float chance_of_negation_per_point = fraction_of_unbreaking * 0.75F;
 * 276:    for (int i = 0; i &lt; damage; i++)
 * 277:       if (random.nextFloat() &lt; chance_of_negation_per_point) points_negated++;
 * 282:    damage -= points_negated;
 * </pre>
 *
 * <p>26.3 的 unbreaking 走附魔 JSON 的 {@code minecraft:item_damage}/{@code remove_binomial}（护甲与工具两套
 * fraction、且概率随等级不同）⇒ 与 R196 的 {@code 0.75 × level/maxLevel} 不一致。此处整体接管该入口：
 * 有 unbreaking 时按 R196 逐点抽样，返回 {@code amount - points_negated}。
 *
 * <p><b>随机源</b>：R196 是 `new Random()`（独立、时间种子），**不**消耗世界 RNG；端口同样 `new java.util.Random()`
 * （不得改用 `level.getRandom()`：那会扰动世界随机序列，违反红线 1）。
 */
@Mixin(EnchantmentHelper.class)
public class R196UnbreakingMixin {
	@Inject(method = "processDurabilityChange", at = @At("HEAD"), cancellable = true)
	private static void mite$r196Unbreaking(ServerLevel level, ItemStack stack, int amount,
			CallbackInfoReturnable<Integer> cir) {
		if (amount < 1) {
			return; // ye:269 `damage >= 1`
		}

		int enchantmentLevel = MiteEnchantments.itemLevel(stack, "minecraft:unbreaking");

		if (enchantmentLevel <= 0) {
			return;
		}

		int maxLevel = MiteEnchantData.numLevels("minecraft:unbreaking", 5);
		float chancePerPoint = ((float) enchantmentLevel / (float) maxLevel) * 0.75F;
		java.util.Random random = new java.util.Random();
		int negated = 0;

		for (int i = 0; i < amount; i++) {
			if (random.nextFloat() < chancePerPoint) {
				negated++;
			}
		}

		cir.setReturnValue(amount - negated);
	}
}
