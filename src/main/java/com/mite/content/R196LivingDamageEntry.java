package com.mite.content;


/**
 * Explicit ordinary of.attackEntityFrom entry. This is NOT an automatic native hurtServer router.
 * The caller creates one Invocation with R196DamageResults.attack; typed super continues that token.
 * A real nested attack creates a new Invocation. Never call hurtServer from these adapter callbacks.
 */
public interface R196LivingDamageEntry {
	/** nn:1679-1709 must decide this explicitly; native hurt(false) is not a decision. */
	enum EntityGate { ADMIT, REJECT, UNSUPPORTED }

	/** R196 Damage/species predicates supplied by the typed source and recipient adapters. */
	record Traits(boolean canBeKnockedBack, boolean weakMelee, boolean egg,
			boolean playerSnowball, boolean canTakeEggDamage, boolean canTakePlayerSnowballDamage,
			boolean knockbackOnly) { }

	interface Adapter {
		/** Must perform nn's exact nil/invulnerability/removal/specific-immunity gates. */
		EntityGate entityEntry(R196DamageResults.Invocation invocation);
		/**
		 * Remaining overridden onEntityDamaged callback, immediately after the actual health write.
		 * Common rz fire accumulation already ran in healthWritten; do not run it twice here.
		 */
		void afterCommonHealthLoss(R196DamageResults.Invocation invocation, float exactHealthLost);
		/** of:759 / na:30-38 records BOTH post-callback health and damage; modern CombatTracker drops health. */
		void recordCombat(R196DamageResults.Invocation invocation, float healthAfterCallback, float amount);
		/**
		 * of:799-857 effects followed by the exact caller's subclass continuation. Called for every
		 * admitted non-nil helper result, including non-negative results. Gate effects on result flags,
		 * never the native boolean. A child backdamage/thorns attack must use a fresh Invocation.
		 */
		void afterLivingHelper(R196DamageResults.Invocation invocation, float amount,
				boolean completelyNewAttack);
	}

	/**
	 * Only explicit typed callers may use this ordinary entry. Player/Wolf/AbstractCubeMob require
	 * their own source-verified entries first and return UNSUPPORTED without any helper mutation.
	 * No implementation unconditionally certifies ENTRY, callback, ye or subclass gaps.
	 */
	R196DamageResults.Outcome mite$attackLivingBase(R196DamageResults.Invocation invocation,
			Traits traits, Adapter adapter);
}
