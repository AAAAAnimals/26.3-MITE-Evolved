package com.mite.content;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code nb.getLootingModifier():347-349} = {@code aaw.g(entity):176-178} = {@code aau.q}（looting）等级。
 *
 * <p>与 {@link MiteButchering}（{@code aau.butchering}/家畜掉落加成）区分：R196 两者是不同附魔、不同调用点。
 */
public final class MiteLooting {
	private MiteLooting() {
	}

	/** R196 {@code nb.getLootingModifier()}：责任攻击者手持武器的 {@code looting} 等级，无则 0。 */
	public static int modifier(DamageSource source) {
		Entity entity = source.getEntity();

		if (!(entity instanceof LivingEntity living)) {
			return 0;
		}

		return level(living.getMainHandItem());
	}

	public static int level(ItemStack stack) {
		return MiteEnchantments.itemLevel(stack, "minecraft:looting");
	}
}
