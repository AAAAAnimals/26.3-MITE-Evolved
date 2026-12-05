package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 鱿鱼（{@code sc}）：{@code sc.java:25-27} 的 {@code az()} **只写 maxHealth 10**，
 * 不写 {@code tp.d} ⇒ 移速取 {@code of.java:98-105} 的 bf()==false 默认 <b>0.1</b>。
 *
 * <p><b>MOB-AUDIT 修复（2026-10-29，属性核定）</b>：端口此前沿用现代 0.7。
 */
@Mixin(Squid.class)
public class R196SquidAttributesMixin {

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196SquidAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.MOVEMENT_SPEED, 0.1);
	}
}
