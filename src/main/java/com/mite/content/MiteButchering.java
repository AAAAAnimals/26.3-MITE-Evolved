package com.mite.content;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** R196 aaw.getButcheringModifier():397-399 and nb.getButcheringModifier():351-353. */
public final class MiteButchering {
	private MiteButchering() {}

	/** Reads only the responsible living attacker's held weapon, with R196's zero fallback. */
	public static int modifier(DamageSource source) {
		Entity entity = source.getEntity();
		if (!(entity instanceof LivingEntity living)) return 0;
		return level(living.getMainHandItem());
	}

	public static int level(ItemStack stack) {
		return MiteEnchantments.itemLevel(stack, "mite:butchering");
	}
}
