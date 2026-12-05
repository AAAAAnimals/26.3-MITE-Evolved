package com.mite.mixin;

import com.mite.content.MiteSquidPrey;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** canonical {@code sc.java:16} {@code private of target}：把鱿鱼当前目标暴露成 {@link MiteSquidPrey}。 */
@Mixin(Squid.class)
public abstract class R196SquidPreyMixin implements MiteSquidPrey {
	@Unique
	private LivingEntity mite$prey;

	@Override
	public LivingEntity mite$getPrey() {
		return this.mite$prey;
	}

	@Override
	public void mite$setPrey(LivingEntity prey) {
		this.mite$prey = prey;
	}
}
