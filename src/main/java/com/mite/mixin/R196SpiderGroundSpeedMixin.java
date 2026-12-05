package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** on.bl:201 supplies movement attribute as forward input; of.bg:1821-1822 uses fixed 0.1 for old AI. */
@Mixin(LivingEntity.class)
public class R196SpiderGroundSpeedMixin {
    @ModifyReturnValue(method = "getFrictionInfluencedSpeed", at = @At("RETURN"))
    private float mite$legacyArachnidAcceleration(float original, float blockFriction) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Spider) || !self.onGround()) return original;
        float drag = blockFriction * 0.91F;
        return 0.1F * (0.16277136F / (drag * drag * drag));
    }
}
