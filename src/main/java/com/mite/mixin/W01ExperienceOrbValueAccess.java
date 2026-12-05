package com.mite.mixin;

import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Allows canonical dragon drops to use the no-random EntityType constructor. */
@Mixin(ExperienceOrb.class)
public interface W01ExperienceOrbValueAccess {
	@Invoker("setValue")
	void mite$setR196OrbValue(int value);
}
