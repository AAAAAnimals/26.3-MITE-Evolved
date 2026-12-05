package com.mite.mixin;

import com.mite.content.MiteAnimalWatcher;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EntityAnimalWatcher:327-331 cancels the breaking overlay before the base death path. */
@Mixin(LivingEntity.class)
public abstract class R196AnimalWatcherDeathMixin {
    @Inject(method = "die", at = @At("HEAD"))
    private void mite$cancelDiggingOnDeath(DamageSource source, CallbackInfo ci) {
        MiteAnimalWatcher watcher = MiteAnimalWatcher.of(this);
        if (watcher != null) watcher.cancelBlockDestruction();
    }
}
