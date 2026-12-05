package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteFluidQuery;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public abstract class R196WaterCurrentMixin {
	@Unique private int mite$waterCurrentTick = Integer.MIN_VALUE;

	/** nn.I:1388-1407 and abw:2930-2970, without changing the platform's eye or lava sensing. */
	@WrapOperation(method = "updateFluidInteraction", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/world/entity/EntityFluidInteraction;applyCurrentTo(Lnet/minecraft/tags/TagKey;Lnet/minecraft/world/entity/Entity;D)V"))
	private void mite$r196WaterCurrent(EntityFluidInteraction tracker, TagKey<Fluid> tag, Entity entity,
			double scale, Operation<Void> original) {
		if (tag != FluidTags.WATER || !(entity instanceof LivingEntity || entity instanceof ItemEntity)) {
			original.call(tracker, tag, entity, scale);
			return;
		}
		// Squid already runs its own R196 water queries; ItemEntity rechecks fluids after movement.
		if (entity instanceof Squid || this.mite$waterCurrentTick == entity.tickCount) return;
		this.mite$waterCurrentTick = entity.tickCount;
		MiteFluidQuery.scanWater(MiteFluidQuery.skewedWaterBox(entity), entity, entity.level(), true);
	}
}
