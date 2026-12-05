package com.mite.mixin;

import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A-341：读档后清掉未恢复材料缓存的剩余酿造时间。 */
@Mixin(BrewingStandBlockEntity.class)
public interface BrewingStandBrewTimeAccess {
	@Accessor("brewTime")
	void mite$setBrewTime(int brewTime);

	@Accessor("ingredient")
	void mite$setIngredient(net.minecraft.world.item.Item ingredient);
}
