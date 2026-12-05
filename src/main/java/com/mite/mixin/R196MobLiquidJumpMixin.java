package com.mite.mixin;

import com.mite.content.MiteWaterfall;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** of:2093-2129: non-cubic mobs receive the same liquid-jump vertical-velocity increment as players. */
@Mixin(Mob.class)
public class R196MobLiquidJumpMixin {
    @Inject(method = "jumpInLiquid", at = @At("HEAD"), cancellable = true)
    private void mite$legacyLiquidImpulse(TagKey<Fluid> type, CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        if (self instanceof AbstractCubeMob || self.isPassenger()) return;
        float modifier = MiteWaterfall.r196LiquidJumpModifier(self);
        self.setDeltaMovement(self.getDeltaMovement().add(0.0, 0.04 * modifier, 0.0));
        ci.cancel();
    }
}
