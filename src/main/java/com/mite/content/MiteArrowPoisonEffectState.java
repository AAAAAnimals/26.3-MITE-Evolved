package com.mite.content;

import net.minecraft.world.effect.MobEffectInstance;
import org.jspecify.annotations.Nullable;

/**
 * Reads the real MobEffectInstance hidden queue and its in-place mutation counter without modifying
 * merge/tick state. The counter is per instance, never process-wide: a synchronous callback may touch
 * another entity's effects during the same tick, and only this poison instance's own writes are
 * evidence for the poison close.
 */
public interface MiteArrowPoisonEffectState {
    boolean mite$arrowPoisonHasHiddenEffect();

    /** Exposes the raw hidden slot so the close can compare identity instead of a boolean. */
    @Nullable MobEffectInstance mite$arrowPoisonHiddenEffect();

    /**
     * Monotonic per-instance counter incremented on every in-place rewrite of this instance
     * (merge, details copy, duration tick, hidden downgrade). A same-duration replacement that
     * restores duration/amplifier to their old values still changes it.
     */
    long mite$arrowPoisonMutationEpoch();
}
