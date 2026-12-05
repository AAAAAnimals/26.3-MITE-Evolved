package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** sd.az:52-55 leaves tp.c's default 0.0 knockback resistance intact. */
@Mixin(IronGolem.class)
public class W01IronGolemKnockbackMixin {
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196Resistance(AttributeSupplier.Builder attributes) {
		return attributes.add(Attributes.KNOCKBACK_RESISTANCE, 0.0);
	}
}
