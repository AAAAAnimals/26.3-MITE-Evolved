package com.mite.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 ss.b/a (ss.java:504-526) persistence compatibility.
 * R196 wrote byte-cast Health, did not persist pickup delay, and decoded
 * Health as an unsigned byte with a missing key default of zero.
 */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityPersistenceMixin {
    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void mite$r196WritePersistence(ValueOutput output, CallbackInfo ci) {
        ItemEntityHealthAccessor self = (ItemEntityHealthAccessor) (Object) this;
        output.putShort("Health", (short) (byte) self.mite$getHealth());
        output.discard("PickupDelay");
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void mite$r196ReadPersistence(ValueInput input, CallbackInfo ci) {
        ItemEntityHealthAccessor self = (ItemEntityHealthAccessor) (Object) this;
        self.mite$setHealth(input.getShortOr("Health", (short) 0) & 255);
        ((ItemEntity) (Object) this).setPickUpDelay(0);
    }
}

