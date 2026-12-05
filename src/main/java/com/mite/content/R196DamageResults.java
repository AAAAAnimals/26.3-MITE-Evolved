package com.mite.content;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Invocation ownership for the R196 result. A superclass continues the SAME explicit Invocation;
 * a real nested attack calls invocation() again. No target/source/amount matching recovers a token.
 * Until the entry and each subclass are adapted, observations are explicitly UNSUPPORTED results,
 * never canonical null and never a reconstruction from the host boolean.
 */
public final class R196DamageResults {
	private R196DamageResults() { }
	private static final ThreadLocal<Invocation> ACTIVE = new ThreadLocal<>();
	private static final ThreadLocal<ItemInvocation> ACTIVE_ITEM = new ThreadLocal<>();
	private static final ThreadLocal<NativeContinuation> NATIVE_CONTINUATION = new ThreadLocal<>();
	/** Method-local direct-entry capture scopes; installed around exactly one native super call. */
	private static final ThreadLocal<ArrayDeque<CaptureScope>> CAPTURES = new ThreadLocal<>();

	public enum Status { SUPPORTED, REJECTED, UNSUPPORTED }
	public enum Gap {
		ENTRY_AND_SUBCLASS_GATES,
		HEALTH_WINDOW_AND_CALLBACK_ORDER,
		COMBAT_HISTORY_CONSUMERS,
		ITEM_OWNER_SEMANTICS,
		ITEM_WORLD_UNIQUES
	}
	public enum ItemRole { HELD, ARMOR }

	/** Completion ledger for the R196 arrow-poison receipt (PHASE67 contract §3). */
	public enum CompletionPath { NATIVE_BASE, TYPED_ENTRY, NOT_ENTERED }
	public enum CompletionState { NORMAL, MISSING_PRODUCER, PROTOCOL_ERROR }
	public enum PoisonDecision { NEGATIVE, NON_NEGATIVE, CANONICAL_REJECTED, UNSUPPORTED }
	/** Narrow, explicit reasons that keep an unsupported completion auditable instead of approximated. */
	public enum UnsupportedReason {
		TARGET_FAMILY,
		SOURCE_OR_STATE,
		TRANSFORM_ORDER_UNPROVEN,
		NATIVE_CAPABILITY_PENDING,
		NESTED_INVOCATION,
		ITEM_OPERATION,
		STATE_CHANGED,
		UNATTRIBUTED_HEALTH_WRITE,
		SPAN_TOKEN_DISAGREEMENT,
		PROJECTION_FLAGS_DISAGREEMENT,
		MISSING_PRODUCER,
		PROTOCOL_CONFLICT,
		GLOBAL_ENTRY_GAPS,
		ITEM_SEMANTICS_GAP,
		EFFECT_STATE,
		DIRTY_ATTRIBUTES,
		COOLDOWN_DELTA,
		STATE_INTERFACE_MISSING
	}

	/** Opaque one-shot handle published on a receipt; it exposes no mutable Invocation surface. */
	public static final class InvocationIdentity {
		private InvocationIdentity() { }
	}
	/** Raw outcome status/gaps are copied unchanged; the poison decision never rewrites them. */
	public record OutcomeSnapshot(Status status, Set<Gap> gaps, boolean rejectedCanonical, boolean reachedLivingHelper) { }
	public record CompletionReceipt(@Nullable InvocationIdentity identity, CompletionPath path, CompletionState state,
			@Nullable Boolean nativeAccepted, @Nullable Boolean returnedProjection, @Nullable OutcomeSnapshot outcome,
			R196EntityDamageResult.@Nullable Snapshot flags, R196HurtObservation.@Nullable Observation nativeSpan,
			PoisonDecision poisonDecision, Set<UnsupportedReason> reasons) { }
	public record Captured<T>(T value, CompletionReceipt receipt) { }

	public static final class Invocation {
		public final @Nullable Invocation parent;
		public final ServerLevel level;
		public final Entity target;
		public final DamageSource source;
		/** Original input retained for callers; canonical mutable Damage amount is damageAmount(). */
		public final float amount;
		private float damageAmount;
		private final R196EntityDamageResult observed;
		private final EnumSet<Gap> gaps = EnumSet.of(Gap.ENTRY_AND_SUBCLASS_GATES, Gap.HEALTH_WINDOW_AND_CALLBACK_ORDER);
		private final InvocationIdentity identity = new InvocationIdentity();
		private boolean rejected;
		private boolean admitted;
		private boolean completed;
		/** Contamination evidence only: nested attacks and item/health mutations are never inferred. */
		private int childCount;
		private int itemCount;
		private int healthWriteCount;
		private float healthLostSum;
		/** A token can own at most one direct-completion lease; identity is kept as evidence. */
		private boolean claimed;
		private @Nullable InvocationIdentity claimedBy;
		private Invocation(@Nullable Invocation parent, ServerLevel level, Entity target, DamageSource source, float amount) {
			this.parent = parent;
			this.level = level;
			this.target = target;
			this.source = source;
			this.amount = amount;
			this.damageAmount = amount;
			this.observed = new R196EntityDamageResult(target);
		}
		public R196EntityDamageResult observedResult() { return observed; }
		/** Damage.setAmount: exact mutable float, never NaN/infinity-normalized by the adapter. */
		public float damageAmount() { return damageAmount; }
		public void damageAmount(float amount) {
			if (ACTIVE.get() != this) throw new IllegalStateException("R196 Damage amount requires its explicit active Invocation");
			damageAmount = amount;
		}
		public void admitLivingHelper() { admitted = true; }
		public boolean reachedLivingHelper() { return admitted; }
		public void unsupported(Gap gap) { gaps.add(gap); }
		/** Only a completed canonical adapter may certify a gap, never a host return value. */
		public void certify(Gap gap) { gaps.remove(gap); }
		/** Explicit canonical early-null decision, not host hurt(false). */
		public void rejectCanonical() { rejected = true; }
		/** Explicit typed early-null state; never inferred from native hurt(false). */
		public boolean rejectedCanonical() { return rejected; }
		public Outcome outcome() {
			if (!gaps.isEmpty()) return new Outcome(Status.UNSUPPORTED, observed, Set.copyOf(gaps));
			return new Outcome(rejected ? Status.REJECTED : Status.SUPPORTED, rejected ? null : observed, Set.of());
		}
		InvocationIdentity identity() { return identity; }
		boolean completed() { return completed; }
		@Nullable InvocationIdentity claimedBy() { return claimedBy; }
		/** One token, one lease: a repeat claim is a protocol conflict, not a silent no-op. */
		boolean markClaimed() {
			if (claimed) return false;
			claimed = true;
			claimedBy = identity;
			return true;
		}
		int childCount() { return childCount; }
		int itemCount() { return itemCount; }
		int healthWriteCount() { return healthWriteCount; }
		float healthLostSum() { return healthLostSum; }
		/** Raw outcome evidence for the receipt; never used to decide the poison decision. */
		OutcomeSnapshot snapshotOutcome() {
			Outcome outcome = outcome();
			return new OutcomeSnapshot(outcome.status(), outcome.gaps(), rejected, admitted);
		}
	}

	public record Outcome(Status status, @Nullable R196EntityDamageResult observedResult, Set<Gap> gaps) {
		/** REJECTED is canonical null; an unsupported adapter cannot be consumed as that null. */
		public @Nullable R196EntityDamageResult canonicalResult() {
			if (status == Status.UNSUPPORTED) throw new IllegalStateException("R196 damage result is unsupported: " + gaps);
			return observedResult;
		}
	}
	@FunctionalInterface public interface Body<T> { T run(Invocation invocation); }
	/** Subclass adapters receive a token; super is continueSame(token,...), nested attacks use invocation(...). */
	@FunctionalInterface public interface Entry { Outcome attackEntityFrom(Invocation invocation); }

	/** Always creates a new token, even for recursive attacks with identical entity/source/amount. */
	public static Invocation invocation(ServerLevel level, Entity target, DamageSource source, float amount) {
		Invocation parent = ACTIVE.get();
		// Contamination evidence for the parent receipt: a nested attack is never a super continuation.
		if (parent != null) parent.childCount++;
		return new Invocation(parent, level, target, source, amount);
	}
	public static @Nullable Invocation current() { return ACTIVE.get(); }
	/** Owner filtering is only for producers, never for deciding nested versus super entry. */
	public static @Nullable Invocation currentFor(Entity target) {
		Invocation invocation = ACTIVE.get();
		return invocation != null && invocation.target == target ? invocation : null;
	}
	public static <T> T execute(Invocation invocation, Body<T> body) {
		Invocation previous = ACTIVE.get();
		if (previous == invocation) return body.run(invocation);
		if (invocation.completed) throw new IllegalStateException("R196 damage Invocation cannot be reused");
		if (invocation.parent != previous) throw new IllegalStateException("R196 damage Invocation parent mismatch");
		ACTIVE.set(invocation);
		try { return body.run(invocation); }
		finally {
			invocation.completed = true;
			if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous);
		}
	}
	public static <T> T continueSame(Invocation invocation, Body<T> superclassBody) {
		if (ACTIVE.get() != invocation) throw new IllegalStateException("R196 super continuation requires its explicit active Invocation");
		return superclassBody.run(invocation);
	}
	@FunctionalInterface public interface NativeCall<T> { T call(); }
	private static final class NativeContinuation {
		private final Invocation invocation;
		private boolean consumed;
		private NativeContinuation(Invocation invocation) { this.invocation = invocation; }
	}

	/**
	 * An explicit, one-use capability for the EXACT direct native-super expression of a typed Entry.
	 * The body must contain only that expression, never pre-super callbacks, attacks or the whole chain.
	 * The existing native executor consumes it BEFORE doing anything that can reenter damage.
	 * No target/source/amount matching chooses continuation. Unconsumed and exceptional exits restore
	 * the previous capability; a consumed ticket remains consumed even when its outer scope is restored.
	 */
	public static <T> T withNativeContinuation(Invocation invocation, NativeCall<T> directSuperCall) {
		if (ACTIVE.get() != invocation)
			throw new IllegalStateException("R196 native continuation requires its explicit active Invocation");
		NativeContinuation previous = NATIVE_CONTINUATION.get();
		NativeContinuation ticket = new NativeContinuation(invocation);
		NATIVE_CONTINUATION.set(ticket);
		try { return directSuperCall.call(); }
		finally {
			if (previous == null) NATIVE_CONTINUATION.remove(); else NATIVE_CONTINUATION.set(previous);
		}
	}

	/** Only the existing sole native executor calls this, before calling its original method. */
	public static @Nullable Invocation consumeNativeContinuation() {
		NativeContinuation ticket = NATIVE_CONTINUATION.get();
		if (ticket == null) return null;
		// Remove immediately: any actual synchronous nested hurt from the native body has no ticket.
		NATIVE_CONTINUATION.remove();
		if (ticket.consumed) return null;
		if (ACTIVE.get() != ticket.invocation)
			throw new IllegalStateException("R196 native continuation Invocation is not active");
		ticket.consumed = true;
		return ticket.invocation;
	}

	/** True while a typed Entry handed its one native-super ticket to the sole executor. */
	static boolean hasPendingNativeContinuation() { return NATIVE_CONTINUATION.get() != null; }

	/** One claimed receipt producer; private state means a lease can be settled exactly once. */
	public static final class CompletionLease {
		private enum LeaseState { CLAIMED, COMPLETED, FAILED }
		private final CaptureScope scope;
		private final Invocation actual;
		private LeaseState state = LeaseState.CLAIMED;
		private CompletionLease(CaptureScope scope, Invocation actual) { this.scope = scope; this.actual = actual; }
		private void requireOpen() {
			if (state != LeaseState.CLAIMED)
				throw new IllegalStateException("R196 completion lease already settled: " + state);
		}
		private void complete(CompletionReceipt receipt) {
			requireOpen();
			state = LeaseState.COMPLETED;
			scope.publish(receipt);
		}
		private void fail() {
			if (state == LeaseState.CLAIMED) state = LeaseState.FAILED;
			scope.abandon();
		}
	}

	/**
	 * The direct-entry proof installed by a typed base call. The native super expression is the only
	 * statement inside captureDirectInheritedBase, so the scope is a per-call stack entry, not a field
	 * and not a thread-wide receipt: an unsupported family never installs one, and a nested attack
	 * claims a fresh scope instead of publishing the outer lease.
	 */
	private static final class CaptureScope {
		private final R196ArrowPoisonDomain.DirectEntryProof proof;
		private final @Nullable Invocation expectedParent;
		private final boolean proofReused;
		private @Nullable Invocation actual;
		private @Nullable CompletionLease lease;
		private @Nullable CompletionReceipt published;
		private @Nullable InvocationIdentity claimedBy;
		private boolean claimed;
		private boolean conflicted;
		private boolean abandoned;
		private CaptureScope(R196ArrowPoisonDomain.DirectEntryProof proof, @Nullable Invocation expectedParent,
				boolean proofReused) {
			this.proof = proof;
			this.expectedParent = expectedParent;
			this.proofReused = proofReused;
		}
		/** A protocol conflict always wins over otherwise normal evidence; the raw payload is preserved. */
		private CompletionReceipt settle() {
			if (conflicted || proofReused) return protocolError(actual, Set.of());
			if (published != null) return published;
			if (claimed) return protocolError(actual, Set.of());
			return missingProducer();
		}
		private void publish(CompletionReceipt receipt) { this.published = receipt; }
		private void abandon() { this.abandoned = true; }
	}

	private static CompletionReceipt missingProducer() {
		return new CompletionReceipt(null, CompletionPath.NOT_ENTERED, CompletionState.MISSING_PRODUCER,
				null, null, null, null, null, PoisonDecision.UNSUPPORTED, Set.of(UnsupportedReason.MISSING_PRODUCER));
	}

	private static CompletionReceipt protocolError(@Nullable Invocation actual, Set<UnsupportedReason> reasons) {
		LinkedHashSet<UnsupportedReason> all = new LinkedHashSet<>(reasons);
		all.add(UnsupportedReason.PROTOCOL_CONFLICT);
		if (actual == null) return new CompletionReceipt(null, CompletionPath.NOT_ENTERED, CompletionState.PROTOCOL_ERROR,
				null, null, null, null, null, PoisonDecision.UNSUPPORTED, Set.copyOf(all));
		return new CompletionReceipt(actual.identity(), CompletionPath.NATIVE_BASE, CompletionState.PROTOCOL_ERROR,
				null, null, actual.snapshotOutcome(), actual.observedResult().freeze(), null,
				PoisonDecision.UNSUPPORTED, Set.copyOf(all));
	}

	/**
	 * Wraps exactly one {@code original.call(entity, source, actualAmount)} of a typed Entry whose
	 * preflight proof is non-null. It installs a result sink only: it creates no Invocation, sets no
	 * ACTIVE token and no native continuation, and it never reads a previous READY observation.
	 * A normal return without a producer is MISSING_PRODUCER; a claimed-but-unpublished return is
	 * PROTOCOL_ERROR; a Throwable is rethrown unchanged and publishes no receipt.
	 */
	public static <T> Captured<T> captureDirectInheritedBase(R196ArrowPoisonDomain.DirectEntryProof proof,
			NativeCall<T> directCall) {
		if (proof == null) throw new IllegalArgumentException("R196 direct base capture requires its preflight proof");
		if (directCall == null) throw new IllegalArgumentException("R196 direct base capture requires exactly one direct call");
		ArrayDeque<CaptureScope> stack = CAPTURES.get();
		if (stack == null) {
			stack = new ArrayDeque<>();
			CAPTURES.set(stack);
		}
		final ArrayDeque<CaptureScope> frames = stack;
		// The proof is single-use: a second capture still runs the direct call but publishes no
		// domain evidence, so a caller cannot replay one preflight across two native calls.
		CaptureScope scope = new CaptureScope(proof, ACTIVE.get(), !proof.tryConsume());
		frames.addLast(scope);
		try {
			T value = directCall.call();
			return new Captured<>(value, scope.settle());
		} catch (RuntimeException | Error failure) {
			scope.abandon();
			throw failure;
		} finally {
			frames.removeLast();
			if (frames.isEmpty()) CAPTURES.remove();
		}
	}

	/**
	 * Claims the innermost unclaimed capture scope for the Invocation the sole executor just created.
	 * Must run after the new token exists and BEFORE execute/body/any callback. Returns null when this
	 * call has no proof of its own (ordinary native entry or a nested attack). A scope that does not
	 * belong to the token is recorded as a protocol conflict instead of publishing evidence.
	 */
	public static @Nullable CompletionLease claimDirectCompletion(Invocation actual) {
		if (actual == null) throw new IllegalArgumentException("R196 direct completion requires its new Invocation");
		ArrayDeque<CaptureScope> stack = CAPTURES.get();
		if (stack == null || stack.isEmpty()) return null;
		// Only the innermost capture is claimable; a claimed inner scope is never skipped to
		// borrow an outer proof that merely happens to share the parent token.
		CaptureScope candidate = stack.peekLast();
		if (candidate.claimed) {
			if (candidate.claimedBy == actual.identity()) candidate.conflicted = true;
			return null;
		}
		// The new token must match the exact entry the proof was minted for, not just its parent.
		if (candidate.expectedParent != actual.parent || ACTIVE.get() != actual.parent
				|| hasPendingNativeContinuation()
				|| candidate.proof.target() != actual.target
				|| candidate.proof.arrow() != actual.source.getDirectEntity()
				|| Float.compare(candidate.proof.amount(), actual.amount) != 0) {
			candidate.conflicted = true;
			return null;
		}
		// One token can own one lease; a second claim for the same Invocation is a conflict.
		if (!actual.markClaimed()) {
			candidate.conflicted = true;
			return null;
		}
		candidate.claimed = true;
		candidate.claimedBy = actual.identity();
		candidate.actual = actual;
		CompletionLease lease = new CompletionLease(candidate, actual);
		candidate.lease = lease;
		return lease;
	}

	/**
	 * Publishes the native completion AFTER execute restored ACTIVE and froze the invocation.
	 * A missing span keeps the original native return but records UNSUPPORTED evidence; it never
	 * fabricates a domain decision from a boolean.
	 */
	public static void completeNative(CompletionLease lease, Invocation actual, boolean nativeAccepted,
			boolean returnedProjection, R196HurtObservation.@Nullable Observation span) {
		if (lease == null) throw new IllegalArgumentException("R196 native completion requires its claimed lease");
		if (lease.actual != actual) throw new IllegalStateException("R196 native completion token mismatch");
		lease.requireOpen();
		// The token must already be closed by execute's finally and ACTIVE back at the parent:
		// publishing from inside the body would let a poison decision escape before the primitive ran.
		if (!actual.completed() || ACTIVE.get() != actual.parent) {
			lease.complete(protocolError(actual, Set.of()));
			return;
		}
		R196EntityDamageResult.Snapshot flags = actual.observedResult().freeze();
		OutcomeSnapshot outcome = actual.snapshotOutcome();
		PoisonDecision decision;
		Set<UnsupportedReason> reasons;
		if (span == null) {
			decision = PoisonDecision.UNSUPPORTED;
			reasons = Set.of(UnsupportedReason.SPAN_TOKEN_DISAGREEMENT);
		} else {
			R196ArrowPoisonDomain.CloseResult closed = R196ArrowPoisonDomain.close(actual, lease.scope.proof,
					nativeAccepted, returnedProjection, span, flags);
			decision = closed.decision();
			reasons = closed.reasons();
		}
		lease.complete(new CompletionReceipt(actual.identity(), CompletionPath.NATIVE_BASE, CompletionState.NORMAL,
				nativeAccepted, returnedProjection, outcome, flags, span, decision, reasons));
	}

	/** Typed entry producer: no native span, no native boolean; CANONICAL_REJECTED only when explicit. */
	public static void completeTyped(CompletionLease lease, Invocation actual, boolean returnedProjection) {
		if (lease == null) throw new IllegalArgumentException("R196 typed completion requires its claimed lease");
		if (lease.actual != actual) throw new IllegalStateException("R196 typed completion token mismatch");
		lease.requireOpen();
		// Same closure rule as the native producer: only a token execute already closed may publish.
		if (!actual.completed() || ACTIVE.get() != actual.parent) {
			lease.complete(protocolError(actual, Set.of()));
			return;
		}
		boolean rejected = actual.rejectedCanonical();
		lease.complete(new CompletionReceipt(actual.identity(), CompletionPath.TYPED_ENTRY, CompletionState.NORMAL,
				null, returnedProjection, actual.snapshotOutcome(), actual.observedResult().freeze(), null,
				rejected ? PoisonDecision.CANONICAL_REJECTED : PoisonDecision.UNSUPPORTED,
				rejected ? Set.of() : Set.of(UnsupportedReason.GLOBAL_ENTRY_GAPS)));
	}

	/** Exceptional exit: the caller rethrows unchanged; no normal receipt is ever published. */
	public static void failCompletion(CompletionLease lease, Invocation actual, Throwable failure) {
		if (lease == null) throw new IllegalArgumentException("R196 failed completion requires its claimed lease");
		if (lease.actual != actual) throw new IllegalStateException("R196 failed completion token mismatch");
		lease.fail();
	}


	public static Outcome attack(ServerLevel level, Entity target, DamageSource source, float amount, Entry entry) {
		Invocation invocation = invocation(level, target, source, amount);
		return execute(invocation, entry::attackEntityFrom);
	}

	/** Exact tracking boundary is the damage helper's actual setHealth, not the entire hurt call. */
	public static void healthWritten(Invocation invocation, float before, float after) {
		invocation.healthWriteCount++;
		invocation.observed.startTrackingHealth(before);
		invocation.observed.finishTrackingHealth(after);
		float lost = invocation.observed.getAmountOfHealthLost();
		if (lost > 0.0F) invocation.healthLostSum += lost;
		// rz:67-72 is invoked by of:751-752 at the actual health write, before destroyed/death/totem.
		if (invocation.observed.entityLostHealth() && invocation.target instanceof MiteLivestock livestock
				&& MiteArmorProtection.isFireDamage(invocation.source)) livestock.mite$recordFireDamage(true);
		// rz:74-79: sphere damage only sets the sheared flag; no wool drop, sound, or sheep-side FX.
		if (invocation.observed.entityLostHealth() && !MiteArmorProtection.isFireDamage(invocation.source)
				&& invocation.target instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep
				&& !sheep.isSheared() && invocation.source.getEntity() instanceof net.minecraft.world.entity.monster.cubemob.Slime) {
			sheep.setSheared(true);
			MiteEntityFX.steamWithHiss(invocation.level, sheep); // rz:75-77, no wool item
		}
		if (invocation.observed.entityLostHealth() && !MiteArmorProtection.isFireDamage(invocation.source)
				&& invocation.target instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep
				&& !sheep.isSheared() && invocation.source.getDirectEntity() instanceof MiteThrownGelatinousSphere) {
			sheep.setSheared(true);
		}
		// Other onEntityDamaged callbacks remain an explicit HEALTH_WINDOW_AND_CALLBACK_ORDER gap.
		// Destruction is recorded by the later explicit death decision, not inferred from health loss.
	}

	/** Explicit local item operation. Item flags are not inferred from stack snapshots. */
	public static final class ItemInvocation {
		public final Invocation owner;
		public final ItemStack stack;
		public final ItemRole role;
		private final R196EntityDamageResult.ItemResult result = new R196EntityDamageResult.ItemResult();
		private ItemInvocation(Invocation owner, ItemStack stack, ItemRole role) {
			this.owner = owner; this.stack = stack; this.role = role;
		}
		public void lostDurability() { result.setItemLostDurability(); }
		public void destroyed() { result.setItemWasDestroyed(); owner.unsupported(Gap.ITEM_WORLD_UNIQUES); }
		public R196EntityDamageResult.ItemResult observedResult() { return result; }
	}
	public record ItemOutcome(Status status, R196EntityDamageResult.ItemResult observedResult) { }
	public static @Nullable ItemInvocation currentItemFor(ItemStack stack) {
		ItemInvocation item = ACTIVE_ITEM.get();
		return item != null && item.stack == stack && ACTIVE.get() == item.owner ? item : null;
	}
	/**
	 * Keeps the existing native mutation exactly once. ye:301-385 owner-specific decay/destruction
	 * is not yet complete: callers get UNSUPPORTED plus operation evidence, never canonical success.
	 */
	public static ItemOutcome damageItem(Invocation invocation, ItemRole role, ItemStack stack,
			int amount, LivingEntity owner, EquipmentSlot slot) {
		if (ACTIVE.get() != invocation || invocation.target != owner)
			throw new IllegalStateException("R196 item damage requires the explicit owning damage Invocation");
		invocation.itemCount++;
		invocation.unsupported(Gap.ITEM_OWNER_SEMANTICS);
		ItemInvocation item = new ItemInvocation(invocation, stack, role);
		ItemInvocation previous = ACTIVE_ITEM.get();
		ACTIVE_ITEM.set(item);
		try { stack.hurtAndBreak(amount, owner, slot); }
		finally { if (previous == null) ACTIVE_ITEM.remove(); else ACTIVE_ITEM.set(previous); }
		if (role == ItemRole.HELD) invocation.observed.applyHeldItemDamageResult(item.result);
		else invocation.observed.applyArmorDamageResult(item.result);
		return new ItemOutcome(Status.UNSUPPORTED, item.result);
	}
}
