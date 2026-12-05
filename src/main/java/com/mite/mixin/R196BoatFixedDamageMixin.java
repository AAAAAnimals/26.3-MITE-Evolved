package com.mite.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.sugar.Local;

/**
 * A-367：R196 sq.java:78-84 船每次有效攻击固定累计 10（创造 1000），不按伤害金额乘 10。
 */
@Mixin(VehicleEntity.class)
public abstract class R196BoatFixedDamageMixin {
	@ModifyArg(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/vehicle/VehicleEntity;setDamage(F)V"))
	private float mite$r196FixedBoatDamage(float value, @Local(argsOnly = true) DamageSource source,
			@Local(argsOnly = true) float damage) {
		VehicleEntity self = (VehicleEntity) (Object) this;
		if (!(self instanceof AbstractBoat)) {
			return value;
		}
		boolean creative = source.getEntity() instanceof Player player && player.getAbilities().instabuild;
		return self.getDamage() + (creative ? 1000.0F : 10.0F);
	}
}
