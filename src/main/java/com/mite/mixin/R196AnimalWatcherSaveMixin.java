package com.mite.mixin;

import com.mite.content.MiteAnimalWatcher;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EntityAnimalWatcher:301-325. The common Mob save path covers Zombie/Ghoul and EarthElemental. */
@Mixin(Mob.class)
public abstract class R196AnimalWatcherSaveMixin {
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mite$saveDigging(ValueOutput output, CallbackInfo ci) {
        MiteAnimalWatcher watcher = MiteAnimalWatcher.of(this);
        if (watcher != null) watcher.save(output);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mite$loadDigging(ValueInput input, CallbackInfo ci) {
        MiteAnimalWatcher watcher = MiteAnimalWatcher.of(this);
        if (watcher != null) watcher.load(input);
    }
}
