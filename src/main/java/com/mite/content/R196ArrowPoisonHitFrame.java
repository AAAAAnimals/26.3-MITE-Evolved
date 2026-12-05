package com.mite.content;

import java.util.LinkedHashSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * One arrow hit's poison window state. It is a pure value object: it reads no entity, launcher,
 * RNG, effect or NBT, and it never performs the poison itself. The legacy tail remains the default
 * whenever any evidence is missing, so an unsupported adapter keeps R196's original TAIL poison
 * instead of silently dropping it or firing a second one.
 */
public final class R196ArrowPoisonHitFrame {
	public enum State { LEGACY_UNSUPPORTED, CLOSED_NON_NEGATIVE, READY_NEGATIVE, CONSUMED }

	private State state = State.LEGACY_UNSUPPORTED;
	private boolean settled;
	private R196DamageResults.@Nullable CompletionReceipt receipt;
	private Set<R196DamageResults.UnsupportedReason> reasons = Set.of();

	private R196ArrowPoisonHitFrame() { }

	public static R196ArrowPoisonHitFrame create() { return new R196ArrowPoisonHitFrame(); }
	public State state() { return state; }
	public R196DamageResults.@Nullable CompletionReceipt receipt() { return receipt; }
	public Set<R196DamageResults.UnsupportedReason> reasons() { return reasons; }

	/** Preflight rejected the domain (or the call never entered it): keep the original TAIL poison. */
	public void legacyUnsupported(Set<R196DamageResults.UnsupportedReason> reasons) {
		requireUnsettled();
		settled = true;
		this.state = State.LEGACY_UNSUPPORTED;
		this.reasons = Set.copyOf(reasons);
	}

	/**
	 * Settles the frame from one producer receipt. Only a NORMAL receipt whose path, native value,
	 * projection and flags agree may become READY_NEGATIVE; everything else degrades to the legacy
	 * tail with the original evidence kept. A contradiction is recorded, never repaired.
	 */
	public void accept(R196DamageResults.CompletionReceipt receipt) {
		if (receipt == null) throw new IllegalArgumentException("R196 arrow poison frame requires a receipt");
		requireUnsettled();
		settled = true;
		this.receipt = receipt;
		LinkedHashSet<R196DamageResults.UnsupportedReason> all = new LinkedHashSet<>(receipt.reasons());
		if (receipt.state() == R196DamageResults.CompletionState.MISSING_PRODUCER) {
			all.add(R196DamageResults.UnsupportedReason.MISSING_PRODUCER);
			settleLegacy(all);
			return;
		}
		if (receipt.state() != R196DamageResults.CompletionState.NORMAL) {
			all.add(R196DamageResults.UnsupportedReason.PROTOCOL_CONFLICT);
			settleLegacy(all);
			return;
		}
		R196DamageResults.PoisonDecision decision = receipt.poisonDecision();
		if (decision == R196DamageResults.PoisonDecision.UNSUPPORTED) {
			settleLegacy(all);
			return;
		}
		if (!evidenceComplete(receipt) || !consistent(receipt, decision)) {
			all.add(R196DamageResults.UnsupportedReason.PROTOCOL_CONFLICT);
			settleLegacy(all);
			return;
		}
		if (decision == R196DamageResults.PoisonDecision.NEGATIVE) {
			this.state = State.READY_NEGATIVE;
			this.reasons = Set.copyOf(all);
			return;
		}
		// NON_NEGATIVE and the typed explicit reject both close the window without a poison draw.
		this.state = State.CLOSED_NON_NEGATIVE;
		this.reasons = Set.copyOf(all);
	}

	/**
	 * Fires the poison exactly once at the canonical count/poison point. Only a READY_NEGATIVE frame
	 * may take it; the frame is CONSUMED before the callback so a throwing callback cannot re-take it.
	 */
	public boolean consumeReady(Runnable poisonAtCorrectPoint) {
		if (poisonAtCorrectPoint == null) throw new IllegalArgumentException("R196 arrow poison requires its callback");
		if (state != State.READY_NEGATIVE) return false;
		state = State.CONSUMED;
		poisonAtCorrectPoint.run();
		return true;
	}

	/**
	 * Legacy fallback at the arrow TAIL. A READY_NEGATIVE frame reaching the tail means the canonical
	 * poison point was skipped, which is a protocol error, not a second poison opportunity.
	 */
	public boolean consumeLegacyTail(Runnable legacyPoison) {
		if (legacyPoison == null) throw new IllegalArgumentException("R196 legacy poison requires its callback");
		if (state == State.READY_NEGATIVE)
			throw new IllegalStateException("R196 arrow poison TAIL reached a READY_NEGATIVE frame");
		if (state != State.LEGACY_UNSUPPORTED) return false;
		state = State.CONSUMED;
		legacyPoison.run();
		return true;
	}

	private void settleLegacy(Set<R196DamageResults.UnsupportedReason> all) {
		this.state = State.LEGACY_UNSUPPORTED;
		this.reasons = Set.copyOf(all);
	}

	private void requireUnsettled() {
		if (settled) throw new IllegalStateException("R196 arrow poison frame settled twice");
	}

	private static boolean evidenceComplete(R196DamageResults.CompletionReceipt receipt) {
		if (receipt.identity() == null || receipt.outcome() == null || receipt.flags() == null) return false;
		// A native completion must carry the original native boolean and the executor projection.
		return receipt.path() != R196DamageResults.CompletionPath.NATIVE_BASE
				|| (receipt.nativeAccepted() != null && receipt.returnedProjection() != null
						&& receipt.nativeSpan() != null);
	}

	private static boolean consistent(R196DamageResults.CompletionReceipt receipt,
			R196DamageResults.PoisonDecision decision) {
		R196EntityDamageResult.Snapshot flags = receipt.flags();
		if (flags == null) return false;
		boolean negative = flags.entityWasNegativelyAffected();
		boolean projection = Boolean.TRUE.equals(receipt.returnedProjection());
		switch (decision) {
			case NEGATIVE:
				return receipt.path() == R196DamageResults.CompletionPath.NATIVE_BASE
						&& projection && negative && receipt.nativeAccepted() != null;
			case NON_NEGATIVE:
				return receipt.path() == R196DamageResults.CompletionPath.NATIVE_BASE
						&& !projection && !negative && receipt.nativeAccepted() != null;
			case CANONICAL_REJECTED:
				return receipt.path() == R196DamageResults.CompletionPath.TYPED_ENTRY
						&& receipt.nativeAccepted() == null && !projection && !negative;
			default:
				return false;
		}
	}
}
