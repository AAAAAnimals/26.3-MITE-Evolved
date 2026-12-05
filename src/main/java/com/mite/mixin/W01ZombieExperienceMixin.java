package com.mite.mixin;

import net.minecraft.world.entity.monster.zombie.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** of.getExperienceValue:2521-2523 and tw's lack of a juvenile XP multiplier. */
@Mixin(Zombie.class)
public abstract class W01ZombieExperienceMixin {
	@ModifyConstant(method = "getBaseExperienceReward", constant = @Constant(doubleValue = 2.5))
	private double mite$noBabyRewardMultiplier(double multiplier) {
		// Keep the super dispatch, including the canonical pigman/species override.
		return 1.0;
	}
}
