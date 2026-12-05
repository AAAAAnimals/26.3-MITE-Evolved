package com.mite.content;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.PoisonMobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.jspecify.annotations.Nullable;

/**
 * The single narrow R196 arrow-poison domain: a plain Pig hit by an ordinary arrow under the exact
 * canonical preconditions. Everything outside it is explicitly unsupported and keeps R196's legacy
 * TAIL poison; nothing here approximates a host boolean or rewrites the raw damage outcome.
 *
 * <p>The class is read-only: preflight never draws RNG, never damages, never clears cooldown or
 * resistance, and never consumes a READY observation. The close step only verifies the producer's
 * own evidence for the token it already produced.
 */
public final class R196ArrowPoisonDomain {
	/** Canonical fresh-window distance: a hit outside it needs the explicit cooldown delta rule. */
	private static final int FRESH_COOLDOWN_TICKS = 10;
	private static final EquipmentSlot[] ARMOR_SLOTS =
			{ EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	private R196ArrowPoisonDomain() { }

	public record DomainCheck(@Nullable DirectEntryProof proof, Set<R196DamageResults.UnsupportedReason> reasons) { }

	/**
	 * Opaque proof that this exact arrow/target pair passed every canonical gate. It can only be
	 * minted here, and completing a native base call requires one, so no other entry can borrow it.
	 */
	public static final class DirectEntryProof {
		private final Pig target;
		private final AbstractArrow arrow;
		private final float amount;
		private final float lastHurt;
		private final int damageCooldown;
		private final boolean freshWindow;
		/** Root effect state, so the close can prove the poison window did not move during the hit. */
		private final boolean hadPoison;
		private final int poisonDuration;
		private final int poisonAmplifier;
		/** Exact poison instance identity plus its own in-place mutation epoch and the table epoch. */
		private final @Nullable MobEffectInstance poisonInstance;
		private final long poisonInstanceEpoch;
		private final int tableEpoch;
		/** One proof authorizes exactly one capture; a second capture is a protocol conflict. */
		private boolean consumed;
		private DirectEntryProof(Pig target, AbstractArrow arrow, float amount, float lastHurt,
				int damageCooldown, boolean freshWindow, boolean hadPoison, int poisonDuration, int poisonAmplifier,
				@Nullable MobEffectInstance poisonInstance, long poisonInstanceEpoch, int tableEpoch) {
			this.target = target;
			this.arrow = arrow;
			this.amount = amount;
			this.lastHurt = lastHurt;
			this.damageCooldown = damageCooldown;
			this.freshWindow = freshWindow;
			this.hadPoison = hadPoison;
			this.poisonDuration = poisonDuration;
			this.poisonAmplifier = poisonAmplifier;
			this.poisonInstance = poisonInstance;
			this.poisonInstanceEpoch = poisonInstanceEpoch;
			this.tableEpoch = tableEpoch;
		}
		/** Marks the single authorized capture; a second use is rejected with a protocol conflict. */
		boolean tryConsume() {
			if (consumed) return false;
			consumed = true;
			return true;
		}
		Pig target() { return target; }
		AbstractArrow arrow() { return arrow; }
		float amount() { return amount; }
	}

	record CloseResult(R196DamageResults.PoisonDecision decision, Set<R196DamageResults.UnsupportedReason> reasons) { }

	/**
	 * Pure gate evaluation. A non-null proof means the caller may wrap its single native super call;
	 * any reason means the hit stays on the existing unsupported path.
	 */
	public static DomainCheck preflight(AbstractArrow arrow, Entity target, DamageSource source, float actualAmount) {
		EnumSet<R196DamageResults.UnsupportedReason> reasons = EnumSet.noneOf(R196DamageResults.UnsupportedReason.class);
		if (arrow == null || target == null || source == null) {
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
			return new DomainCheck(null, Set.copyOf(reasons));
		}
		if (!(target instanceof Pig pig) || pig.getClass() != Pig.class) {
			reasons.add(R196DamageResults.UnsupportedReason.TARGET_FAMILY);
			return new DomainCheck(null, Set.copyOf(reasons));
		}
		// Same ServerLevel, ordinary arrow source, canonical non-immune/fast/fresh state.
		if (!(pig.level() instanceof ServerLevel level) || level != arrow.level())
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		if (source.getDirectEntity() != arrow || !source.is(DamageTypes.ARROW))
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FREEZING)
				|| source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(DamageTypeTags.BYPASSES_COOLDOWN))
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		if (!Float.isFinite(actualAmount) || actualAmount < 1.0F)
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		// R196 rejects hits whose velocity is still below one block per tick. A non-finite
		// lengthSqr (NaN velocity) must fail the gate instead of passing a NaN comparison.
		double speedSqr = arrow.getDeltaMovement().lengthSqr();
		if (!Double.isFinite(speedSqr) || speedSqr < 1.0D)
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		if (arrow.isOnFire() || arrow.getRemainingFireTicks() > 0) reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		if (arrow.getPierceLevel() != 0) reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		// Target family state: alive, non-lethal, not immune/using/blocking, no absorption or riders.
		if (!pig.isAlive() || pig.isRemoved()) reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		if (pig.getHealth() <= actualAmount) reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		if (pig.isPermanentlyInvulnerable()) reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		if (pig.isUsingItem() || pig.isBlocking()) reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		if (pig.getAbsorptionAmount() > 0.0F) reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		if (!pig.getPassengers().isEmpty() || pig.getVehicle() != null)
			reasons.add(R196DamageResults.UnsupportedReason.SOURCE_OR_STATE);
		// Canonical state has no item operation of any kind pending on the target.
		if (!pig.getMainHandItem().isEmpty() || !pig.getOffhandItem().isEmpty())
			reasons.add(R196DamageResults.UnsupportedReason.ITEM_OPERATION);
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (!pig.getItemBySlot(slot).isEmpty()) reasons.add(R196DamageResults.UnsupportedReason.ITEM_OPERATION);
		}
		effectGate(pig, reasons);
		if (!pig.getAttributes().getAttributesToUpdate().isEmpty())
			reasons.add(R196DamageResults.UnsupportedReason.DIRTY_ATTRIBUTES);
		MiteArrowPoisonTargetState.Snapshot snapshot;
		if (!(pig instanceof MiteArrowPoisonTargetState targetState)) {
			reasons.add(R196DamageResults.UnsupportedReason.STATE_INTERFACE_MISSING);
			return new DomainCheck(null, Set.copyOf(reasons));
		}
		snapshot = targetState.mite$arrowPoisonTargetState();
		// Real host cooldown, not an inferred health-window approximation. A non-finite
		// lastHurt must fail the gate: NaN makes every delta comparison false and would escape it.
		boolean fresh = pig.damageCooldownTime <= FRESH_COOLDOWN_TICKS;
		float lastHurt = snapshot.lastHurt();
		if (!Float.isFinite(lastHurt)) {
			reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		} else if (!fresh && !(actualAmount <= lastHurt) && actualAmount - lastHurt < 1.0F) {
			reasons.add(R196DamageResults.UnsupportedReason.COOLDOWN_DELTA);
		}
		// Only one native base continuation may be in flight; a nested ticket is not this proof.
		if (R196DamageResults.hasPendingNativeContinuation())
			reasons.add(R196DamageResults.UnsupportedReason.NATIVE_CAPABILITY_PENDING);
		if (!reasons.isEmpty()) return new DomainCheck(null, Set.copyOf(reasons));
		EffectRoot root = effectRoot(pig, snapshot);
		return new DomainCheck(new DirectEntryProof(pig, arrow, actualAmount, lastHurt,
				pig.damageCooldownTime, fresh, root.hadPoison(), root.duration(), root.amplifier(),
				root.instance(), root.instanceEpoch(), root.tableEpoch()), Set.of());
	}

	/**
	 * Narrow close for the token the producer already completed. It answers the poison decision only:
	 * the raw outcome status/gaps are copied unchanged by the receipt, so a contradiction degrades the
	 * decision to UNSUPPORTED instead of rewriting evidence.
	 *
	 * <p>This is NOT a first/last span comparison. The verdict is only mintable from real producer
	 * evidence: how many times the tracked setHealth actually ran and how much health each write moved
	 * (a transient damage-then-restore writes twice and is unsupported), whether an effect was added,
	 * cured, extended or had its hidden slot touched inside the root call, whether the canonical
	 * equipment stayed empty, and whether the executor projection still equals the frozen flags.
	 */
	static CloseResult close(R196DamageResults.Invocation actual, DirectEntryProof proof, boolean nativeAccepted,
			boolean returnedProjection, R196HurtObservation.Observation span, R196EntityDamageResult.Snapshot flags) {
		EnumSet<R196DamageResults.UnsupportedReason> reasons = EnumSet.noneOf(R196DamageResults.UnsupportedReason.class);
		Entity target = actual.target;
		if (!(target instanceof Pig pig) || pig.getClass() != Pig.class) {
			reasons.add(R196DamageResults.UnsupportedReason.TARGET_FAMILY);
			return new CloseResult(R196DamageResults.PoisonDecision.UNSUPPORTED, Set.copyOf(reasons));
		}
		if (proof.target != target || proof.arrow != actual.source.getDirectEntity())
			reasons.add(R196DamageResults.UnsupportedReason.SPAN_TOKEN_DISAGREEMENT);
		if (span.target() != target) {
			reasons.add(R196DamageResults.UnsupportedReason.SPAN_TOKEN_DISAGREEMENT);
		} else if (span.nativeAccepted() != nativeAccepted) {
			reasons.add(R196DamageResults.UnsupportedReason.SPAN_TOKEN_DISAGREEMENT);
		} else if (span.entityWasNegativelyAffected() != flags.entityWasNegativelyAffected()) {
			reasons.add(R196DamageResults.UnsupportedReason.SPAN_TOKEN_DISAGREEMENT);
		}
		if (actual.childCount() > 0) reasons.add(R196DamageResults.UnsupportedReason.NESTED_INVOCATION);
		if (actual.itemCount() > 0) reasons.add(R196DamageResults.UnsupportedReason.ITEM_OPERATION);
		int writes = actual.healthWriteCount();
		// A refusal legitimately writes no health; a real write must be the single owned, negative one.
		if (writes > 1) {
			reasons.add(R196DamageResults.UnsupportedReason.UNATTRIBUTED_HEALTH_WRITE);
		} else if (writes == 1) {
			if (actual.healthLostSum() <= 0.0F) reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
			else if (Math.abs(actual.healthLostSum() - flags.amountOfHealthLost()) > 1.0E-4F)
				reasons.add(R196DamageResults.UnsupportedReason.UNATTRIBUTED_HEALTH_WRITE);
		} else if (flags.entityLostHealth()) {
			reasons.add(R196DamageResults.UnsupportedReason.UNATTRIBUTED_HEALTH_WRITE);
		}
		if (!pig.isAlive() || pig.isRemoved() || pig.getHealth() <= 0.0F)
			reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		if (!pig.getMainHandItem().isEmpty() || !pig.getOffhandItem().isEmpty())
			reasons.add(R196DamageResults.UnsupportedReason.ITEM_OPERATION);
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (!pig.getItemBySlot(slot).isEmpty()) reasons.add(R196DamageResults.UnsupportedReason.ITEM_OPERATION);
		}
		if (pig.getAbsorptionAmount() > 0.0F) reasons.add(R196DamageResults.UnsupportedReason.STATE_CHANGED);
		effectGate(pig, reasons);
		// Real producer evidence, not entry/exit shape alone: the entity's table epoch catches an
		// "add then cure" that leaves the table looking identical, the exact instance identity plus
		// its own in-place epoch catches a same-duration replacement or details copy, and the shape
		// check below still guards duration/amplifier drift.
		MiteArrowPoisonTargetState.Snapshot current;
		if (!(pig instanceof MiteArrowPoisonTargetState currentState)) {
			reasons.add(R196DamageResults.UnsupportedReason.STATE_INTERFACE_MISSING);
			current = null;
		} else {
			current = currentState.mite$arrowPoisonTargetState();
		}
		if (current != null) {
			EffectRoot root = effectRoot(pig, current);
			if (root.tableEpoch() != proof.tableEpoch
					|| root.instance() != proof.poisonInstance
					|| (root.hadPoison() && root.instanceEpoch() != proof.poisonInstanceEpoch)) {
				reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			}
			// The root poison window must be byte-identical inside the hit: no add, cure, extension or reset.
			if (root.hadPoison() != proof.hadPoison
					|| (proof.hadPoison && (root.duration() != proof.poisonDuration
							|| root.amplifier() != proof.poisonAmplifier))) {
				reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			}
		}
		boolean negative = flags.entityWasNegativelyAffected();
		if (returnedProjection != negative)
			reasons.add(R196DamageResults.UnsupportedReason.PROJECTION_FLAGS_DISAGREEMENT);
		if (!reasons.isEmpty())
			return new CloseResult(R196DamageResults.PoisonDecision.UNSUPPORTED, Set.copyOf(reasons));
		return new CloseResult(negative ? R196DamageResults.PoisonDecision.NEGATIVE
				: R196DamageResults.PoisonDecision.NON_NEGATIVE, Set.of());
	}

	/** Root-level poison identity plus the attempt epochs that prove the window did not move. */
	private record EffectRoot(boolean hadPoison, int duration, int amplifier, @Nullable MobEffectInstance instance,
			long instanceEpoch, int tableEpoch) { }

	private static EffectRoot effectRoot(Pig pig, MiteArrowPoisonTargetState.Snapshot snapshot) {
		int tableEpoch = snapshot.effectMutationEpoch();
		var effects = pig.getActiveEffects();
		if (effects.isEmpty()) return new EffectRoot(false, 0, -1, null, 0L, tableEpoch);
		MobEffectInstance instance = effects.iterator().next();
		long epoch = instance instanceof MiteArrowPoisonEffectState state ? state.mite$arrowPoisonMutationEpoch() : -1L;
		return new EffectRoot(true, instance.getDuration(), instance.getAmplifier(), instance, epoch, tableEpoch);
	}

	/** Effects are empty, or exactly the vanilla Poison amp 0 with a finite positive, hidden-free duration. */
	private static void effectGate(Pig pig, Set<R196DamageResults.UnsupportedReason> reasons) {
		var effects = pig.getActiveEffects();
		if (effects.isEmpty()) return;
		if (effects.size() > 1) {
			reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			return;
		}
		MobEffectInstance instance = effects.iterator().next();
		// Exact canonical classes: a custom MobEffect or a MobEffectInstance subclass is not the
		// frozen vanilla poison instance the contract read, so it must not mint poison evidence.
		if (instance.getClass() != MobEffectInstance.class) {
			reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			return;
		}
		if (!instance.is(MobEffects.POISON)
				|| instance.getEffect().value().getClass() != PoisonMobEffect.class) {
			reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			return;
		}
		int duration = instance.getDuration();
		if (instance.getAmplifier() != 0) {
			reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			return;
		}
		if (duration <= 0 || duration == MobEffectInstance.INFINITE_DURATION) {
			reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
			return;
		}
		if (!(instance instanceof MiteArrowPoisonEffectState effectState)) {
			reasons.add(R196DamageResults.UnsupportedReason.STATE_INTERFACE_MISSING);
			return;
		}
		if (effectState.mite$arrowPoisonHasHiddenEffect()) {
			reasons.add(R196DamageResults.UnsupportedReason.EFFECT_STATE);
		}
	}
}
