package com.mite.mixin;

import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** O-298 修复：`BrewingStandBlockEntity.fuel` 是 private，静态 @Redirect 处理器用本 accessor 读取。 */
@Mixin(BrewingStandBlockEntity.class)
public interface BrewingStandFuelAccessor {
	@Accessor("fuel")
	int mite$fuel();
}
