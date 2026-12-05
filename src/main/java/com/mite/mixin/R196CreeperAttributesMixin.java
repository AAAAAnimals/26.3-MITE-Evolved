package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 苦力怕基类 {@code tf.az():24-26}：movementSpeed 0.25；maxHealth 未设 → 默认 20、
 * attackDamage 承 {@code tm} 默认 2；followRange 承 {@code tm:237-240} = 32。R196 无护甲属性 → {@code ARMOR 0}。
 */
@Mixin(Creeper.class)
public class R196CreeperAttributesMixin {
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196CreeperAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
