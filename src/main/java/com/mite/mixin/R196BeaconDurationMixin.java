package com.mite.mixin;

import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** R196 arw.u:34/39: both beacon effect requests last exactly 180 ticks. */
@Mixin(BeaconBlockEntity.class)
public abstract class R196BeaconDurationMixin {
    @ModifyArg(
            method = "applyEffects(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffectInstance;<init>(Lnet/minecraft/core/Holder;IIZZ)V"),
            index = 1, require = 2, allow = 2)
    private static int mite$r196BeaconDuration(int originalDuration) {
        return 180;
    }
}
