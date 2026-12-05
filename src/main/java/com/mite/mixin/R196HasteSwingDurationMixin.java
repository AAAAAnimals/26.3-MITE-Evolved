package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps command-amplified haste from erasing an otherwise visible swing. */
@Mixin(LivingEntity.class)
public abstract class R196HasteSwingDurationMixin {
    @ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
    private int mite$keepHasteSwingVisible(int duration, SwingAnimation animation) {
        // R196 of:1363-1375,1411-1424: keep the original duration when a visible envelope is possible.
        // The R196 endpoint mixin maps 1.0 to zero, so a one-tick duration has no interior sample.
        // Preserve intentional zero/NONE animations and do not touch the mining-speed calculation.
        if (duration < 2 && animation.duration() > 0 && animation.type() != SwingAnimationType.NONE
                && MobEffectUtil.hasDigSpeed((LivingEntity) (Object) this)) {
            return 2;
        }
        return duration;
    }
}
