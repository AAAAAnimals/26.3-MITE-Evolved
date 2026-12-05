package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 of.e:1688-1695: water drag is 0.8 for players regardless of sprint. */
@Mixin(LivingEntity.class)
public abstract class R196PlayerWaterDragMixin {
    @ModifyExpressionValue(method = "travelInWater", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isSprinting()Z"))
    private boolean mite$noModernSprintWaterDrag(boolean sprinting) {
        return (Object) this instanceof Player ? false : sprinting;
    }
}
