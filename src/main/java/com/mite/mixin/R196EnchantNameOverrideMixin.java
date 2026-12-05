package com.mite.mixin;

import com.mite.content.MiteEnchantDisplayContext;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 附魔名按**持有物品类别**改写（S3 装饰）：
 *
 * <pre>
 * aar.java:6-9   getTranslatedName(yc item) { return this == l &amp;&amp; item instanceof ya ? "Slaying" : super; }
 *                （l = id 16 = 锋利 sharpness；ya = 斧族：斧/战斧/短柄斧）
 * aau.java:87-90 getTranslatedName(level, stack) = name + " " + 本地化等级数字（hasLevels() 时）
 * EnchantmentPiercing.java:6-9  getTranslatedName(yc item) { return item instanceof ya ? "Cleaving" : super; }
 * </pre>
 *
 * <p>现代 {@code Enchantment.getFullname(Holder,int)} 没有物品参数 ⇒ 在
 * {@link R196EnchantNameMixin} 置入的 tooltip 上下文（当前物品栈）内，对斧族物品把
 * {@code minecraft:sharpness} 显示为 {@code Slaying}、{@code mite:piercing} 显示为 {@code Cleaving}，
 * 并保持原版的灰色样式与 {@code enchantment.level.N} 后缀规则。
 */
@Mixin(Enchantment.class)
public abstract class R196EnchantNameOverrideMixin {
	@Inject(method = "getFullname", at = @At("HEAD"), cancellable = true)
	private static void mite$r196ItemDependentName(Holder<Enchantment> enchantment, int level,
			CallbackInfoReturnable<Component> cir) {
		ItemStack stack = MiteEnchantDisplayContext.current();

		if (stack == null || !MiteEnchantDisplayContext.isR196AxeFamily(stack)) {
			return;
		}

		String id = enchantment.unwrapKey()
				.map(key -> key.identifier().toString())
				.orElse(null);

		String name = null;

		if ("minecraft:sharpness".equals(id)) {
			name = "Slaying"; // aar:6-9
		} else if ("mite:piercing".equals(id)) {
			name = "Cleaving"; // EnchantmentPiercing:6-9
		}

		if (name == null) {
			return;
		}

		MutableComponent result = Component.literal(name).withStyle(ChatFormatting.GRAY);

		if (level != 1 || enchantment.value().getMaxLevel() != 1) { // 与 Enchantment.getFullname:178-180 同规则
			result.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + level));
		}

		cir.setReturnValue(result);
	}
}
