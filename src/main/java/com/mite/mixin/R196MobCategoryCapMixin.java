package com.mite.mixin;

import net.minecraft.world.entity.MobCategory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 生物类别每区块上限（{@code oh.java:2-5}）：{@code a(th)=50}（敌对）、{@code animal(rp)=10}、
 * {@code c(rn)=5}（环境/蝙蝠族）、{@code aquatic(se)=5}。
 *
 * <p>现代 {@code MobCategory}: MONSTER 70、CREATURE 10、AMBIENT 15、WATER_CREATURE 5。
 * 故 MONSTER 70→50、AMBIENT 15→5；CREATURE/WATER_CREATURE 与 R196 一致。
 * R196 无 AXOLOTLS/UNDERGROUND_WATER_CREATURE/WATER_AMBIENT 对应类别 → 保留现代值（登记）。
 */
@Mixin(MobCategory.class)
public class R196MobCategoryCapMixin {
	@ModifyReturnValue(method = "getMaxInstancesPerChunk", at = @At("RETURN"))
	private int mite$r196MaxInstancesPerChunk(int original) {
		MobCategory self = (MobCategory) (Object) this;

		return switch (self) {
			case MONSTER -> 50; // R196 oh.a:2
			case AMBIENT -> 5;  // R196 oh.c:4
			default -> original;
		};
	}
}
