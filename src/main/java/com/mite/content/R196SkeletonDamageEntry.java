package com.mite.content;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;

/**
 * The first actual typed recipient: tr -> tm -> on -> og -> of -> nn.
 * Exact vanilla Skeleton recipients and explicit source identities only. The caller must preflight
 * supports() BEFORE any helper mutation; unsupported native families keep the existing executor.
 * A typed super call continues the explicit Invocation, never a virtual self.hurtServer call.
 */
public final class R196SkeletonDamageEntry implements R196DamageResults.Entry, R196LivingDamageEntry.Adapter {
	public interface Effects {
		void recordCombat(R196DamageResults.Invocation invocation, float healthAfterCallback, float amount);
		void afterLivingHelper(R196DamageResults.Invocation invocation, float amount, boolean completelyNewAttack);
	}

	private final Skeleton target;
	private final Effects effects;

	public R196SkeletonDamageEntry(Skeleton target, Effects effects) {
		if (target.getClass() != Skeleton.class)
			throw new IllegalArgumentException("R196 ordinary skeleton entry requires the exact vanilla class");
		this.target = target;
		this.effects = effects;
	}

	/** A narrow source mapping, not a tag-based grant to modern damage types. No RNG or mutation. */
	public static boolean supports(LivingEntity target, DamageSource source, float amount) {
		if (target.getClass() != Skeleton.class || !Float.isFinite(amount)) return false;
		Entity responsible = source.getEntity();
		if (responsible != null && !(responsible instanceof LivingEntity)) return false;
		// og:1680-1682 calls nn.pushOutOfBlocks. At ticks 0/1 that method is explicitly a no-op;
		// tick 2 needs the original RNG-table collision search and remains outside this first scope.
		if (source.is(DamageTypes.IN_WALL) && target.tickCount == 2) return false;
		if (source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.PLAYER_ATTACK))
			return responsible instanceof LivingEntity && source.getDirectEntity() == responsible;
		if (source.is(DamageTypes.ARROW)) return source.getDirectEntity() instanceof AbstractArrow;
		if (source.is(DamageTypes.THROWN))
			return source.getDirectEntity() instanceof ThrownEgg || source.getDirectEntity() instanceof Snowball;
		return source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.LAVA)
				|| source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.STARVE)
				|| source.is(DamageTypes.CACTUS) || source.is(DamageTypes.FALL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
				|| source.is(DamageTypes.GENERIC) || MiteDamageSources.hasMagicAspect(source) || source.is(DamageTypes.WITHER)
				|| source.is(DamageTypes.FALLING_ANVIL) || source.is(DamageTypes.FALLING_BLOCK)
				|| MiteDamageSources.isWater(source) || MiteDamageSources.isReverseDrown(source)
				|| MiteDamageSources.isMelt(source) || MiteDamageSources.isPoison(source)
				|| MiteDamageSources.isAbsolute(source);
	}

	@Override public R196DamageResults.Outcome attackEntityFrom(R196DamageResults.Invocation invocation) {
		if (R196DamageResults.current() != invocation || invocation.target != target)
			throw new IllegalStateException("R196 skeleton entry requires its explicit active owning Invocation");
		if (!supports(target, invocation.source, invocation.damageAmount())) return invocation.outcome();
		// og is outside of/nn: this early-null precedes even nil and invulnerability checks.
		if (invocation.source.is(DamageTypes.IN_WALL) && target.tickCount < 3) {
			invocation.rejectCanonical(); // nn:2232 returns 0 at ticks 0/1, so no push-out side effects.
			invocation.certify(R196DamageResults.Gap.ENTRY_AND_SUBCLASS_GATES);
			return invocation.outcome();
		}
		DamageSource source = invocation.source;
		boolean egg = source.getDirectEntity() instanceof ThrownEgg;
		boolean playerSnowball = source.getDirectEntity() instanceof Snowball && source.getEntity() instanceof Player;
		boolean melee = source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.PLAYER_ATTACK);
		var traits = new R196LivingDamageEntry.Traits(true,
				melee && source.getEntity() instanceof Player player && R196WeakStrike.weak(player), egg, playerSnowball,
				false, false, false); // of:2581-2587 / nn:2920-2922; no modern egg/snowball health damage.
		R196DamageResults.continueSame(invocation, active ->
				((R196LivingDamageEntry) target).mite$attackLivingBase(active, traits, this));
		// tm:24-35 consumes the SAME result after all of's side effects. It never tests host hurt(bool).
		var result = invocation.observedResult();
		if (!invocation.rejectedCanonical() && !result.entityWasDestroyed() && result.entityWasNegativelyAffected()) {
			Entity responsible = source.getEntity();
			if (target.getFirstPassenger() != responsible && target.getVehicle() != responsible && responsible != target)
				target.setTarget((LivingEntity) responsible); // supports() guarantees null or LivingEntity.
		}
		invocation.certify(R196DamageResults.Gap.ENTRY_AND_SUBCLASS_GATES);
		return invocation.outcome();
	}

	@Override public R196LivingDamageEntry.EntityGate entityEntry(R196DamageResults.Invocation invocation) {
		if (invocation.damageAmount() <= 0.0F || target.isInvulnerable() || target.isRemoved())
			return R196LivingDamageEntry.EntityGate.REJECT;
		DamageSource source = invocation.source;
		if (!MiteDamageImmunity.bypassesSpecificImmunities(source)) {
			// tr:340-347: the explicit R196 subtype1 can live in the same modern Skeleton class.
			if (((MiteSkeletonTypeHolder) target).mite$getSkeletonType() == 1
					&& (MiteArmorProtection.isFireDamage(source) || source.is(DamageTypes.LAVA)))
				return R196LivingDamageEntry.EntityGate.REJECT;
			// tr:356-358. Source responsibility, not a new owner lookup or a broad projectile tag.
			if (source.is(DamageTypes.ARROW) && (source.getEntity() instanceof Skeleton
					|| source.getEntity() instanceof WitherSkeleton)) return R196LivingDamageEntry.EntityGate.REJECT;
			// tr.aY()=undead: of.breathesAir=false, nn's nb.l/wither immunity. Poison is distinct.
			if (source.is(DamageTypes.DROWN) || source.is(DamageTypes.WITHER))
				return R196LivingDamageEntry.EntityGate.REJECT;
		}
		return R196LivingDamageEntry.EntityGate.ADMIT;
	}

	@Override public void afterCommonHealthLoss(R196DamageResults.Invocation invocation, float exactHealthLost) {
		// tr/tm/on/og/of do not override nn.onEntityDamaged:1712-1713: this callback is exactly empty.
	}

	@Override public void recordCombat(R196DamageResults.Invocation invocation, float healthAfterCallback, float amount) {
		effects.recordCombat(invocation, healthAfterCallback, amount);
	}

	@Override public void afterLivingHelper(R196DamageResults.Invocation invocation, float amount, boolean completelyNewAttack) {
		effects.afterLivingHelper(invocation, amount, completelyNewAttack);
	}
}
