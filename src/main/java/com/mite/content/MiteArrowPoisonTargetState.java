package com.mite.content;

/** Read-only, transient state owned by the existing LivingEntity damage mixin. */
public interface MiteArrowPoisonTargetState {
    /**
     * {@code effectMutationEpoch} counts every attempt to write this entity's effect table
     * (add/force-add/remove/remove-all/death clear) since the entity was created. It is the only
     * evidence that a "add then cure" transient happened inside the hit window, because the table
     * shape is identical at entry and exit. It deliberately stays an attempt counter: an entry that
     * does not change the table still counts, which only ever errs towards UNSUPPORTED.
     */
    record Snapshot(float lastHurt, int knockbackResistantTicks, int effectMutationEpoch) { }
    Snapshot mite$arrowPoisonTargetState();
}
