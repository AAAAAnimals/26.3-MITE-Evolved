package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 26.3 适配：{@code moveControl} 声明于 {@code Mob}（{@code AbstractCubeMob} mixin 无法直接写）。 */
@Mixin(Mob.class)
public interface MobMoveControlAccessor {
	@SuppressWarnings("rawtypes")
	@Accessor("moveControl")
	void mite$setMoveControl(MoveControl moveControl);
}
