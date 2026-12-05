package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 蜘蛛基类 {@code EntityArachnid.az():111-117}：maxHealth 12、followRange 28、movementSpeed 1.0、
 * attackDamage 4。R196 无护甲属性 → {@code ARMOR 0}。
 *
 * <p>R196 蛛形 movementSpeed 1.0 远高于现代默认 0.3，按 R196 忠实取值。
 * <p>端口 MITE 蛛形（`MiteWoodSpider`/`MitePhaseSpider`/`MiteDemonSpider`/`MiteBlackWidow`）覆写自身 R196 值。
 */
@Mixin(Spider.class)
public class R196SpiderAttributesMixin {
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196SpiderAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.MAX_HEALTH, 12.0)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 1.0)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
