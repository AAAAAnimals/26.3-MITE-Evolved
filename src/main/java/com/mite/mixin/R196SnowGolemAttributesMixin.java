package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.SnowGolem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 雪傀儡 {@code sb.az():9-12}（{@code sb extends rv}）：maxHealth 8、movementSpeed 0.2
 * （现代为 maxHealth 4 / speed 0.2）。
 */
@Mixin(SnowGolem.class)
public abstract class R196SnowGolemAttributesMixin extends net.minecraft.world.entity.animal.golem.AbstractGolem {
	protected R196SnowGolemAttributesMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.animal.golem.AbstractGolem> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}

	/** sb.attackEntityFrom:114-123; scale in the original order before base handling. */
	@Override
	public boolean hurtServer(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, float amount) {
		if (!source.is(com.mite.content.MiteDamageSources.MELT)) amount *= 2.0F;
		if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow && amount > 1.0F) {
			amount *= 0.5F;
			if (amount < 1.0F) amount = 1.0F;
		}
		return super.hurtServer(level, source, amount);
	}
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196SnowGolemAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.MAX_HEALTH, 8.0);
	}
}
