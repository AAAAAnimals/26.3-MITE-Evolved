package com.mite.mixin;

import com.mite.food.MiteFallDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Canonical rs.b(float):373-395; deliberately does not call the inherited fall-distance path. */
@Mixin(AbstractHorse.class)
public abstract class W01R196HorseFallMixin {
    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void mite$r196HorseFall(double fallDistance, float damageModifier, DamageSource source,
            CallbackInfoReturnable<Boolean> cir) {
        AbstractHorse self = (AbstractHorse) (Object) this;
        boolean damaged = false;
        if (self.level() instanceof ServerLevel level) {
            float distance = (float) fallDistance;
            if (distance > 1.0F) self.playSound(SoundEvents.HORSE_LAND, 0.4F, 1.0F);
            float damage = MiteFallDamage.calculateR196(self, distance)[1];
            if (damage >= 1.0F) {
                self.hurtServer(level, self.damageSources().fall(), damage);
                var passenger = self.getFirstPassenger();
                if (passenger != null) passenger.hurtServer(level, self.damageSources().fall(), damage * 0.5F);
                BlockPos pos = new BlockPos(Mth.floor(self.getX()), Mth.floor(self.getY() - 0.2 - self.yRotO), Mth.floor(self.getZ()));
                var state = level.getBlockState(pos);
                if (!state.isAir()) {
                    var sound = state.getSoundType();
                    level.playSound(null, self.getX(), self.getY(), self.getZ(), sound.getStepSound(),
                            self.getSoundSource(), sound.getVolume() * 0.5F, sound.getPitch() * 0.75F);
                }
                damaged = true;
            }
        }
        cir.setReturnValue(damaged);
    }
}
