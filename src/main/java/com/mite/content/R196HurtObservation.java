package com.mite.content;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Immutable, per-invocation observation of one native {@code LivingEntity.hurtServer} call.
 *
 * <p>Canonical basis: R196 {@code EntityDamageResult.java:1-181}, specifically the seven flags that
 * make up {@code entityWasNegativelyAffected} (:20-28), the health-window tracking pair
 * ({@code startTrackingHealth} :62-64 / {@code finishTrackingHealth} :66-73) and the item flags
 * ({@code ItemDamageResult.java:5-25}). The mutable algebra itself lives in
 * {@link R196EntityDamageResult}; this class only <em>observes</em> a native call and freezes the
 * result, because the consumers of this project (F-0598 wolf sit, F-0608 hellhound ignition,
 * F-0687 cube subtype effect) must read the flags after {@code hurtServer} has already returned.
 *
 * <h2>Lifecycle and staleness discipline</h2>
 * One captured observation = exactly one native call, with no global "last result" bit. Capture is
 * bracketed by {@link #begin(LivingEntity)} / {@link #finish(LivingEntity, boolean, boolean)} (or
 * {@link #abort(LivingEntity)} on a throw) inside the same wrap method that performs the native
 * call. A finished observation may be read only through {@link #take(LivingEntity)}, which consumes
 * it, so the same invocation cannot be replayed by a later consumer; nested hurt calls on the same
 * entity are stacked LIFO and never collide. A new native call on the same entity drops any
 * unconsumed observation of the previous call, and an observation that is never taken is dropped
 * together with its frame - so a stale flag set can never be paired with the wrong invocation.
 *
 * <h2>Canonical traps this class keeps</h2>
 * <ul>
 *   <li>{@code setEntityLostHealth(amount)} is a no-op for {@code amount <= 0.0F}
 *       ({@code EntityDamageResult.java:52-60}), so a call that only heals leaves
 *       {@code entity_lost_health} false even though {@code entity_was_affected} becomes true
 *       ({@code :66-73}). {@link #entityLostHealth()} therefore requires a strictly positive health
 *       drop, and {@link #entityWasAffected()} is not the complement of
 *       {@link #entityWasNegativelyAffected()}.</li>
 *   <li>{@code entity_was_destroyed} counts inside {@code entityWasNegativelyAffected}
 *       ({@code :20-28}), so callers that need the non-destroyed form must use
 *       {@link #entityWasNegativelyAffectedButNotDestroyed()} explicitly.</li>
 *   <li>Destroying an item never implies durability loss ({@code ItemDamageResult.java:9-25}); the
 *       snapshot comparison below keeps those two flags mutually exclusive.</li>
 * </ul>
 */
public final class R196HurtObservation {
	private R196HurtObservation() { }

	/** Canonical ye:301-385 walks the four armor slots individually; 26.3 has no getArmorSlots(). */
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	private static final ThreadLocal<IdentityHashMap<LivingEntity, ArrayDeque<Pending>>> PENDING =
			ThreadLocal.withInitial(IdentityHashMap::new);
	private static final ThreadLocal<IdentityHashMap<LivingEntity, ArrayDeque<Observation>>> READY =
			ThreadLocal.withInitial(IdentityHashMap::new);

	/** Snapshot of the three facts canonical care about: item identity, count and damage value. */
	public record SlotSnapshot(@Nullable Item item, int count, int damage) {
		public static SlotSnapshot of(ItemStack stack) {
			if (stack.isEmpty()) return new SlotSnapshot(null, 0, 0);
			return new SlotSnapshot(stack.getItem(), stack.getCount(), stack.getDamageValue());
		}
		public boolean empty() { return item == null; }

		/** ye:301-385: same non-empty item with a larger damage value lost durability. */
		public boolean lostDurabilityComparedTo(SlotSnapshot before, SlotSnapshot after) {
			return !before.empty() && !after.empty()
					&& before.item() == after.item() && after.damage() > before.damage();
		}
		/** Destroyed = the stack is gone, was replaced, or lost count; never also "durability lost". */
		public boolean destroyedComparedTo(SlotSnapshot before, SlotSnapshot after) {
			return !before.empty()
					&& (after.empty() || after.item() != before.item() || after.count() < before.count());
		}
	}

	private static final class Pending {
		private final float healthBefore;
		private final SlotSnapshot heldBefore;
		private final List<SlotSnapshot> armorBefore;
		private Pending(LivingEntity target) {
			this.healthBefore = target.getHealth();
			this.heldBefore = SlotSnapshot.of(target.getMainHandItem());
			List<SlotSnapshot> armor = new ArrayList<>(ARMOR_SLOTS.length);
			for (EquipmentSlot slot : ARMOR_SLOTS) armor.add(SlotSnapshot.of(target.getItemBySlot(slot)));
			this.armorBefore = List.copyOf(armor);
		}
	}

	/**
	 * One native hurtServer call. {@code nativeAccepted} is the host boolean, used only as the
	 * "was anything applied at all" precondition; every canonical flag below is derived from
	 * snapshots, never from that boolean alone.
	 */
	public record Observation(LivingEntity target, boolean nativeAccepted, boolean entityWasAffected,
			boolean entityWasKnockedBack, boolean entityLostHealth, boolean entityWasDestroyed,
			float amountOfHealthLost, SlotSnapshot heldBefore, SlotSnapshot heldAfter,
			List<SlotSnapshot> armorBefore, List<SlotSnapshot> armorAfter) {

		/**
		 * Canonical null mapping: a refused call (invulnerability, already dying, source immunity) is
		 * the port's equivalent of the null EntityDamageResult the callers early-return on. A call
		 * that never reached the native body yields no observation at all instead, so consumers must
		 * treat a null {@link #take(LivingEntity)} exactly like a rejected observation.
		 */
		public boolean canonicalRejected() { return !nativeAccepted; }

		public boolean entityHeldItemLostDurability() {
			return heldBefore.lostDurabilityComparedTo(heldBefore, heldAfter);
		}

		public boolean entityHeldItemWasDestroyed() {
			return heldBefore.destroyedComparedTo(heldBefore, heldAfter);
		}

		public boolean entityArmorLostDurability() {
			for (int i = 0; i < ARMOR_SLOTS.length; i++)
				if (armorBefore.get(i).lostDurabilityComparedTo(armorBefore.get(i), armorAfter.get(i))) return true;
			return false;
		}

		public boolean entityArmorWasDestroyed() {
			for (int i = 0; i < ARMOR_SLOTS.length; i++)
				if (armorBefore.get(i).destroyedComparedTo(armorBefore.get(i), armorAfter.get(i))) return true;
			return false;
		}

		/** EntityDamageResult.java:20-28, in canonical order, with no generic affected flags. */
		public boolean entityWasNegativelyAffected() {
			return entityWasKnockedBack || entityLostHealth || entityWasDestroyed
					|| entityHeldItemLostDurability() || entityHeldItemWasDestroyed()
					|| entityArmorLostDurability() || entityArmorWasDestroyed();
		}

		public boolean entityWasNegativelyAffectedButNotDestroyed() {
			return entityWasNegativelyAffected() && !entityWasDestroyed;
		}

		public boolean entityLostHealthButWasNotDestroyed() {
			return entityLostHealth && !entityWasDestroyed;
		}

		/** :150-152: true only when nothing at all was affected, healing included. */
		public boolean hadNoEffect() { return !entityWasAffected; }
	}

	/** Opens the window immediately before the single native call. */
	public static void begin(LivingEntity target) {
		// A new native call makes every earlier, unconsumed observation of this entity stale: drop it
		// now so no consumer can ever pair a flag set with the wrong hurt invocation.
		READY.get().remove(target);
		PENDING.get().computeIfAbsent(target, ignored -> new ArrayDeque<>()).addLast(new Pending(target));
	}

	/** Discards the open window after a throw: no observation may be published for a failed call. */
	public static void abort(LivingEntity target) {
		ArrayDeque<Pending> stack = PENDING.get().get(target);
		if (stack == null) return;
		if (!stack.isEmpty()) stack.removeLast();
		if (stack.isEmpty()) PENDING.get().remove(target);
	}

	/**
	 * Closes the window after the native call and publishes the frozen observation. The knockback
	 * bit must be the value observed at this exact RETURN, because the typed invocation is torn down
	 * right after; callers that cannot supply it pass {@code false}.
	 */
	public static void finish(LivingEntity target, boolean nativeAccepted, boolean knockedBackFlag) {
		finishAndPublish(target, nativeAccepted, knockedBackFlag);
	}

	/** Returns only this token's freshly completed span; never consumes/peeks READY. */
	public static @Nullable Observation finishForInvocation(R196DamageResults.Invocation actual,
			boolean nativeAccepted, boolean knockedBackFlag) {
		if (R196DamageResults.current() != actual || !(actual.target instanceof LivingEntity target))
			throw new IllegalStateException("R196 native span requires its active owning Invocation");
		return finishAndPublish(target, nativeAccepted, knockedBackFlag);
	}

	private static @Nullable Observation finishAndPublish(LivingEntity target, boolean nativeAccepted,
			boolean knockedBackFlag) {
		ArrayDeque<Pending> stack = PENDING.get().get(target);
		if (stack == null || stack.isEmpty()) return null;
		Pending pending = stack.removeLast();
		if (stack.isEmpty()) PENDING.get().remove(target);

		float healthAfter = target.getHealth();
		float amountLost = pending.healthBefore - healthAfter;
		boolean lostHealth = nativeAccepted && amountLost > 0.0F;
		boolean destroyed = nativeAccepted && !target.isAlive();
		SlotSnapshot heldAfter = SlotSnapshot.of(target.getMainHandItem());
		List<SlotSnapshot> armorAfter = new ArrayList<>(ARMOR_SLOTS.length);
		for (EquipmentSlot slot : ARMOR_SLOTS) armorAfter.add(SlotSnapshot.of(target.getItemBySlot(slot)));
		Observation observation = new Observation(target, nativeAccepted, nativeAccepted,
				knockedBackFlag, lostHealth, destroyed, lostHealth ? amountLost : 0.0F,
				pending.heldBefore, heldAfter, pending.armorBefore, List.copyOf(armorAfter));
		READY.get().computeIfAbsent(target, ignored -> new ArrayDeque<>()).addLast(observation);
		return observation;
	}

	/**
	 * Consumes the most recent finished observation for this target. Returns null when the last call
	 * never reached the native body (skeleton adapter path), when it threw, or when another consumer
	 * already took it - in all three cases the caller must behave like canonical null, not like a
	 * non-negative result.
	 */
	public static @Nullable Observation take(LivingEntity target) {
		ArrayDeque<Observation> stack = READY.get().get(target);
		if (stack == null || stack.isEmpty()) return null;
		Observation observation = stack.removeLast();
		if (stack.isEmpty()) READY.get().remove(target);
		return observation;
	}

	/** Non-consuming peek; only for assertions and receipt checks, never for consumer decisions. */
	public static @Nullable Observation peek(LivingEntity target) {
		ArrayDeque<Observation> stack = READY.get().get(target);
		return stack == null || stack.isEmpty() ? null : stack.peekLast();
	}
}
