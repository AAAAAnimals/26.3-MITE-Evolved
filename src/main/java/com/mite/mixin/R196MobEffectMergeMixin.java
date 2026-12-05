package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteArrowPoisonEffectState;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-345: verified nj:30-43 merges one effect, never a hidden queue; nj:75-89 expires it at zero.
 * nj:140-153 persists only id/amplifier/duration/ambient. Host presentation flags remain presentation data.
 * PARTIAL input boundary: the host Details codec parses a supplied hidden_effect before construction;
 * valid hidden data is discarded here, but malformed modern hidden data may still reject decoding.
 */
@Mixin(MobEffectInstance.class)
public abstract class R196MobEffectMergeMixin implements MiteArrowPoisonEffectState {
    @Shadow private int duration;
    @Shadow private int amplifier;
    @Shadow private boolean ambient;
    @Shadow private MobEffectInstance hiddenEffect;

    /**
     * In-place mutation counter for this exact instance. A same-duration replacement or a
     * setDetailsFrom copy that restores the old duration/amplifier still bumps it, which is the only
     * way the poison close can see a transient rewrite that leaves the field values identical.
     * Per instance, never process-wide: a synchronous callback may rewrite another entity's effect.
     */
    @Unique private long mite$arrowPoisonMutationEpoch;

    /** Read-only access to the canonical hidden-effect slot; every merge path above still discards it. */
    @Override public boolean mite$arrowPoisonHasHiddenEffect() {
        return this.hiddenEffect != null;
    }

    @Override public @Nullable MobEffectInstance mite$arrowPoisonHiddenEffect() {
        return this.hiddenEffect;
    }

    @Override public long mite$arrowPoisonMutationEpoch() {
        return this.mite$arrowPoisonMutationEpoch;
    }

    /** Includes public explicit-hidden construction, copy construction, CODEC and STREAM_CODEC construction. */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void mite$r196DiscardConstructedHidden(CallbackInfo ci) {
        this.hiddenEffect = null;
    }

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void mite$r196Merge(MobEffectInstance incoming, CallbackInfoReturnable<Boolean> cir) {
        this.mite$arrowPoisonMutationEpoch++;
        MobEffectInstance self = (MobEffectInstance) (Object) this;
        if (!self.getEffect().equals(incoming.getEffect())) {
            com.mite.MiteMod.LOGGER.warn("This method should only be called for matching effects!");
        }
        this.hiddenEffect = null;
        // These three clauses must stay mutually exclusive: successful amplifier/duration branches do not copy ambient.
        if (incoming.getAmplifier() > this.amplifier) {
            this.amplifier = incoming.getAmplifier();
            this.duration = incoming.getDuration();
        } else if (incoming.getAmplifier() == this.amplifier && this.duration < incoming.getDuration()) {
            this.duration = incoming.getDuration();
        } else if (!incoming.isAmbient() && this.ambient) {
            this.ambient = incoming.isAmbient();
        }
        // of:574-576 always notifies/reapplies attributes after a merge. LivingEntity:1024 gates that on this boolean.
        cir.setReturnValue(true);
    }

    /** ni:30 / ne:1-17 inherits ni:125-148: absorption has interval -1 and never performs a tick effect. */
    @WrapOperation(method = "tickServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/Runnable;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffect;shouldApplyEffectTickThisTick(II)Z"), require = 1)
    private boolean mite$r196AbsorptionHasNoPeriodicEffect(MobEffect effect, int tickCount, int amplification,
            Operation<Boolean> original) {
        if (((MobEffectInstance) (Object) this).is(MobEffects.ABSORPTION)) {
            return false;
        }
        return original.call(effect, tickCount, amplification);
    }

    /** Both tickServer and tickClient use this guard. Canonical nj:75-84 has no infinite (-1) duration sentinel. */
    @Inject(method = "hasRemainingDuration", at = @At("HEAD"), cancellable = true)
    private void mite$r196PositiveDurationOnly(CallbackInfoReturnable<Boolean> cir) {
        this.hiddenEffect = null;
        cir.setReturnValue(this.duration > 0);
    }

    /** nj:87-89 decrements only the active duration after the tick caller's positive-duration check. */
    @Inject(method = "tickDownDuration", at = @At("HEAD"), cancellable = true)
    private void mite$r196TickOnlyActive(CallbackInfo ci) {
        this.mite$arrowPoisonMutationEpoch++;
        this.hiddenEffect = null;
        --this.duration;
        ci.cancel();
    }

    /** Neither server nor client may revive a previously weaker/longer effect or run a downgrade notification. */
    @Inject(method = "downgradeToHiddenEffect", at = @At("HEAD"), cancellable = true)
    private void mite$r196NoHiddenRestore(CallbackInfoReturnable<Boolean> cir) {
        this.mite$arrowPoisonMutationEpoch++;
        this.hiddenEffect = null;
        cir.setReturnValue(false);
    }

    /** Defensive redundancy: update/downgrade copy six fields through this private helper. */
    @Inject(method = "setDetailsFrom", at = @At("HEAD"))
    private void mite$r196CountDetailsCopy(MobEffectInstance other, CallbackInfo ci) {
        this.mite$arrowPoisonMutationEpoch++;
    }

    /** The shared CODEC/STREAM_CODEC accessor must emit no hidden queue, including after loading modern saves. */
    @Inject(method = "asDetails", at = @At("HEAD"))
    private void mite$r196NoHiddenPersistence(CallbackInfoReturnable<?> cir) {
        this.hiddenEffect = null;
    }
}
