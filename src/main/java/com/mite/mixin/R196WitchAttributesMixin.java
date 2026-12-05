package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Witch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 女巫（{@code tv}）：{@code tv.java:98-104} 的 {@code az()} 写 maxHealth 26、movementSpeed 0.25，
 * **不写** {@code tp.b} ⇒ followRange 取 {@code tm.java:237-241} 重写的 <b>32</b>（现代默认 16）。
 *
 * <p><b>MOB-AUDIT 修复（2026-10-29，属性核定）</b>。
 */
@Mixin(Witch.class)
public class R196WitchAttributesMixin {

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196WitchAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.FOLLOW_RANGE, 32.0);
	}
}
