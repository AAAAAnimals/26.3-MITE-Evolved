package com.mite.mixin;

import com.mite.content.MiteEntityIdentity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * R196 tr.a(oi):232-237 versus modern AbstractSkeleton.finalizeSpawn:123-126.
 *
 * <p>The host consumes a pickup-probability float immediately after equipment and
 * before Halloween selection. R196 sets pickup unconditionally, so only that first
 * draw is suppressed for the R196 Skeleton identity; the two Halloween draws retain
 * their original order and source.</p>
 */
@Mixin(AbstractSkeleton.class)
public abstract class R196AbstractSkeletonFinalizeSpawnMixin {
    @WrapOperation(
            method = "finalizeSpawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 0))
    private float mite$skipR196PickupRoll(RandomSource random, Operation<Float> original) {
        AbstractSkeleton self = (AbstractSkeleton) (Object) this;
        // tr.a(oi):232 has no pickup probability; don't consume the host roll.
        return MiteEntityIdentity.isR196Tr(self) ? 1.0F : original.call(random);
    }

    @WrapOperation(
            method = "finalizeSpawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;setCanPickUpLoot(Z)V"))
    private void mite$forceR196Pickup(AbstractSkeleton mob, boolean ignored, Operation<Void> original) {
        AbstractSkeleton self = (AbstractSkeleton) (Object) mob;
        // tr.a(oi):232 sets h(true) immediately before the Halloween checks.
        original.call(mob, MiteEntityIdentity.isR196Tr(self) || ignored);
    }
}
