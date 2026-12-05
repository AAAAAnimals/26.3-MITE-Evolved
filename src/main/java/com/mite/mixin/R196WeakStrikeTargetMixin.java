package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mite.content.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** of:687-698,799-851,902-950. Shared base knockback precedes the health-damage window. */
@Mixin(LivingEntity.class)
public abstract class R196WeakStrikeTargetMixin implements R196WeakStrike.KnockbackState, R196LivingDamageEntry,
		R196SkeletonDamageEntry.Effects, R196CombatHistory.Accessor, MiteArrowPoisonTargetState {
	@Override public boolean mite$entityWasKnockedBack() {
		var invocation = R196DamageResults.currentFor((LivingEntity) (Object) this);
		return invocation != null && invocation.observedResult().entityWasKnockedBack();
	}
	/** Read-only snapshot of the canonical poison-window inputs; never clears any of them. */
	@Override public MiteArrowPoisonTargetState.Snapshot mite$arrowPoisonTargetState() {
		return new MiteArrowPoisonTargetState.Snapshot(this.lastHurt, this.mite$knockbackResistantTicks,
				this.mite$arrowPoisonEffectEpoch);
	}
	/**
	 * Attempt counter for this entity's effect table. Every real write entry bumps it, so an
	 * "add then cure" that leaves the table shape untouched is still visible at the close.
	 */
	@Unique private int mite$arrowPoisonEffectEpoch;
	@Unique private int mite$knockbackResistantTicks;
	@Unique private float mite$r196HurtDirection;
	@Unique private boolean mite$weakHelperHandled;
	@Unique private boolean mite$completelyNewAttack;
	@Shadow protected abstract void playHurtSound(DamageSource source);
	@Shadow protected float lastHurt;
	@Shadow protected abstract float getDamageAfterArmorAbsorb(DamageSource source, float amount);
	@Shadow protected abstract void internalSetAbsorptionAmount(float amount);
	@Unique private float mite$healthAtNewDamageWindow;
	@Unique private R196CombatHistory mite$r196CombatHistory;
	@Shadow protected net.minecraft.world.entity.EntityReference<Player> lastHurtByPlayer;
	@Shadow protected int lastHurtByPlayerMemoryTime;
	@Shadow protected abstract net.minecraft.sounds.SoundEvent getDeathSound();

	@Override public R196CombatHistory mite$combatHistory() {
		if (this.mite$r196CombatHistory == null) this.mite$r196CombatHistory = new R196CombatHistory();
		return this.mite$r196CombatHistory;
	}

	@Override public void recordCombat(R196DamageResults.Invocation invocation, float healthAfterCallback, float amount) {
		LivingEntity self = (LivingEntity) (Object) this;
		String suffix = null;
		// na:16-27 / of:964-969: only these two blocks count, never the modern climbable tag.
		var pos = net.minecraft.core.BlockPos.containing(self.getX(), self.getBoundingBox().minY, self.getZ());
		var block = self.level().getBlockState(pos);
		if (block.is(net.minecraft.world.level.block.Blocks.LADDER)) suffix = "ladder";
		else if (block.is(net.minecraft.world.level.block.Blocks.VINE)) suffix = "vines";
		else if (self.isInWater()) suffix = "water";
		this.mite$combatHistory().record(invocation.source, self.tickCount, healthAfterCallback, amount,
				suffix, (float) self.fallDistance);
		// The exact three parameters are now retained; native death-message/stat consumers remain explicit gaps.
		invocation.unsupported(R196DamageResults.Gap.COMBAT_HISTORY_CONSUMERS);
	}

	@Override public void afterLivingHelper(R196DamageResults.Invocation invocation, float amount, boolean completelyNewAttack) {
		LivingEntity self = (LivingEntity) (Object) this;
		var result = invocation.observedResult();
		if (!result.entityWasNegativelyAffected()) return;
		if (completelyNewAttack) {
			// The existing no-red protocol is exact for knockback-only. Red feedback is an explicit gap below.
			if (!result.entityLostHealth()) R196WeakHurtPayload.send(invocation.level, self);
			if (result.entityWasDestroyed()) self.makeSound(this.getDeathSound());
			else if (result.entityWasKnockedBack() || result.entityLostHealth()) this.playHurtSound(invocation.source);
		}
		if (!MiteDamageSources.isDrowning(invocation.source)) self.syncVelocity = true;
		self.walkAnimation.setSpeed(1.5F);
		this.mite$r196HurtDirection = 0.0F;
		Entity responsible = invocation.source.getEntity();
		if (responsible == null) this.mite$r196HurtDirection = (int) (Math.random() * 2.0) * 180;
		else {
			MiteDespawnCounter.refresh((Mob) self, -1200);
			if (responsible instanceof Mob mob) MiteDespawnCounter.refresh(mob, -1200);
			if (responsible instanceof LivingEntity living) {
				self.setLastHurtByMob(living);
				((MiteLastHarming) self).mite$setLastHarmingEntity(living);
				// tr:97-98 is undead, so of:2489 cannot enter its flee lottery. No nextInt(2) here.
			}
			if (responsible instanceof Player player) {
				if (!(invocation.source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball))
					this.lastHurtByPlayerMemoryTime = 100;
				self.setLastHurtByPlayer(player, this.lastHurtByPlayerMemoryTime);
				MiteDespawnCounter.refresh((Mob) self, -9600);
			} else if (responsible instanceof net.minecraft.world.entity.animal.wolf.Wolf wolf && wolf.isTame()) {
				this.lastHurtByPlayerMemoryTime = 100;
				this.lastHurtByPlayer = null;
			}
		}
		if (result.entityWasDestroyed()) self.die(invocation.source);
		// Client red state, exact legacy death consumers and source-context followups are not certified.
	}

	/**
	 * Ordinary explicit typed entry, of:770-862. The existing native executor is unchanged until
	 * each family's typed gate/callback adapter is installed; merely implementing this interface
	 * never causes native hurtServer to call it recursively.
	 */
	@Override public R196DamageResults.Outcome mite$attackLivingBase(R196DamageResults.Invocation invocation,
			R196LivingDamageEntry.Traits traits, R196LivingDamageEntry.Adapter adapter) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (R196DamageResults.current() != invocation || invocation.target != self)
			throw new IllegalStateException("R196 living base entry requires its explicit active owning Invocation");
		// These families have canonical overrides which cannot be bypassed by an inherited interface.
		if (self instanceof Player || self instanceof net.minecraft.world.entity.animal.wolf.Wolf
				|| self instanceof net.minecraft.world.entity.monster.cubemob.AbstractCubeMob) return invocation.outcome();
		if (invocation.reachedLivingHelper())
			throw new IllegalStateException("R196 living helper cannot execute twice for one Invocation");
		R196LivingDamageEntry.EntityGate gate = adapter.entityEntry(invocation);
		if (gate == R196LivingDamageEntry.EntityGate.UNSUPPORTED) return invocation.outcome();
		if (gate == R196LivingDamageEntry.EntityGate.REJECT) {
			invocation.rejectCanonical();
			return invocation.outcome();
		}
		DamageSource source = invocation.source;
		float amount = invocation.damageAmount();
		// The mandatory typed nn gate precedes these of-only gates; do not equate host immunity to nn.
		if (self.getHealth() <= 0.0F || MiteArmorProtection.isFireDamage(source)
				&& self.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) {
			invocation.rejectCanonical();
			return invocation.outcome();
		}
		if (source.is(net.minecraft.world.damagesource.DamageTypes.FALLING_ANVIL)
				|| source.is(net.minecraft.world.damagesource.DamageTypes.FALLING_BLOCK)) {
			var helmet = self.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
			if (!helmet.isEmpty()) {
				int wear = (int) (amount * 4.0F + self.getRandom().nextFloat() * amount * 2.0F);
				com.mite.content.MiteArmorDamage.damageWornStack(invocation, helmet, wear,
						self, net.minecraft.world.entity.EquipmentSlot.HEAD, source);
				amount *= 0.75F;
				invocation.damageAmount(amount);
			}
		}
		if (amount <= 0.0F) return invocation.outcome();
		if (amount < 1.0F) {
			amount = 1.0F;
			invocation.damageAmount(amount);
		}
		boolean completelyNewAttack = self.damageCooldownTime * 2 <= 20;
		float resultingAmount = this.mite$runLivingHealthHelper(invocation, traits, adapter, amount);
		adapter.afterLivingHelper(invocation, resultingAmount, completelyNewAttack);
		return invocation.outcome();
	}

	/** of:687-766. No native actuallyHurt call, host return reconstruction, sanitization or cooldown tag. */
	@Unique private float mite$runLivingHealthHelper(R196DamageResults.Invocation invocation,
			R196LivingDamageEntry.Traits traits, R196LivingDamageEntry.Adapter adapter, float amount) {
		LivingEntity self = (LivingEntity) (Object) this;
		DamageSource source = invocation.source;
		var result = invocation.observedResult();
		invocation.admitLivingHelper();
		if (traits.canBeKnockedBack()) this.mite$knockBack(source.getEntity(), traits.weakMelee() ? 0.6F : 1.0F, result);
		if (traits.weakMelee() || traits.egg() && !traits.canTakeEggDamage()
				|| traits.playerSnowball() && !traits.canTakePlayerSnowballDamage() || traits.knockbackOnly()) return amount;
		if (self.damageCooldownTime * 2 <= 20) {
			this.lastHurt = amount;
			this.mite$healthAtNewDamageWindow = self.getHealth(); // of:714 ax; no persistence in R196.
			self.damageCooldownTime = 20;
			self.hurtTime = self.hurtDuration = 10;
		} else {
			if (amount <= this.lastHurt) return amount;
			float reduction = this.lastHurt;
			this.lastHurt = amount;
			amount -= reduction;
			invocation.damageAmount(amount);
		}
		// The difference test is AFTER updating lastHurt; sub-half-heart differences do not call defense.
		if (amount < 1.0F) return amount;
		if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow
				&& source.getEntity() instanceof Player shooter) MiteArrowRecovery.tryAddArrow(self, arrow, shooter);
		// This invokes the existing owned fixed-defense HEAD producer exactly once, not modern magic twice.
		amount = this.getDamageAfterArmorAbsorb(source, amount);
		invocation.damageAmount(amount);
		if (amount > 0.0F) {
			float beforeAbsorption = amount;
			amount = Math.max(amount - self.getAbsorptionAmount(), 0.0F);
			this.mite$setR196Absorption(self.getAbsorptionAmount() - (beforeAbsorption - amount));
			if (amount < 1.0F) amount = 1.0F;
		} else this.lastHurt = 0.0F;
		float before = self.getHealth();
		self.setHealth(before - amount);
		R196DamageResults.healthWritten(invocation, before, self.getHealth());
		if (result.entityLostHealth()) adapter.afterCommonHealthLoss(invocation, result.getAmountOfHealthLost());
		if (self.getHealth() <= 0.0F) result.setEntityWasDestroyed();
		adapter.recordCombat(invocation, self.getHealth(), amount);
		if (!(self instanceof Player)) this.mite$setR196Absorption(self.getAbsorptionAmount() - amount);
		// Absorption changes helper-local amount only; subclasses observe Damage's post-defense amount.
		return invocation.damageAmount();
	}

	/** of:2344-2349 only clamps below zero; host setAbsorptionAmount also clamps to a modern maximum. */
	@Unique private void mite$setR196Absorption(float amount) {
		if (amount < 0.0F) amount = 0.0F;
		this.internalSetAbsorptionAmount(amount);
	}

	@WrapMethod(method = "hurtServer")
	private boolean mite$baseKnockbackResult(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
		LivingEntity self = (LivingEntity) (Object) this;
		var continuation = R196DamageResults.consumeNativeContinuation();
		var invocation = continuation != null ? continuation : R196DamageResults.invocation(level, self, source, amount);
		// Only an explicit one-use native-super capability can continue the typed Entry's token.
		// It has already been removed; actual nested attacks from the body always get new tokens.
		// A direct-entry proof installed around this exact hurt call is claimed BEFORE execute, so the
		// receipt producer is fixed before any callback can reenter damage. Families without a proof
		// (ordinary native entry, nested attack) get no lease and publish nothing.
		var lease = continuation == null ? R196DamageResults.claimDirectCompletion(invocation) : null;
		// Locals rather than a holder type: the evidence is written exactly once at the native RETURN.
		boolean[] evidenceRecorded = new boolean[1];
		boolean[] evidenceNativeAccepted = new boolean[1];
		boolean[] evidenceReturnedProjection = new boolean[1];
		R196HurtObservation.Observation[] evidenceSpan = new R196HurtObservation.Observation[1];
		R196DamageResults.Body<Boolean> executor = active -> {
			boolean previousWeak = this.mite$weakHelperHandled;
			boolean previousNew = this.mite$completelyNewAttack;
			this.mite$weakHelperHandled = false;
			this.mite$completelyNewAttack = self.damageCooldownTime <= 10;
			try {
				if (continuation == null && R196SkeletonDamageEntry.supports(self, source, amount)) {
					var entry = new R196SkeletonDamageEntry(
							(net.minecraft.world.entity.monster.skeleton.Skeleton) self, this);
					R196DamageResults.continueSame(active, entry::attackEntityFrom);
					// Native API projection of an explicit typed result, never the reverse reconstruction.
					return !active.rejectedCanonical() && active.observedResult().entityWasNegativelyAffected();
				}
				// Canonical EntityDamageResult span: observe ONLY the native call - snapshot before/after
				// (health, main hand, four armor slots), then publish one immutable result at RETURN.
				R196HurtObservation.begin(self);
				boolean nativeResult;
				try {
					nativeResult = original.call(level, source, amount);
				} catch (RuntimeException | Error failure) {
					R196HurtObservation.abort(self);
					throw failure;
				}
				boolean knockedBack = active.observedResult().entityWasKnockedBack();
				// The knockback bit is only valid at this exact RETURN; freeze all seven flags now.
				// The span is still published into READY for the existing peek/take consumers; the
				// completion receipt carries the same fresh Observation as separate audit evidence.
				R196HurtObservation.Observation span = R196HurtObservation.finishForInvocation(active, nativeResult, knockedBack);
				evidenceRecorded[0] = true;
				evidenceNativeAccepted[0] = nativeResult;
				evidenceReturnedProjection[0] = nativeResult || knockedBack;
				evidenceSpan[0] = span;
				if (!this.mite$weakHelperHandled && !nativeResult && knockedBack)
					this.mite$negativeKnockbackResult(level, source);
				return nativeResult || knockedBack;
			} finally {
				this.mite$weakHelperHandled = previousWeak;
				this.mite$completelyNewAttack = previousNew;
			}
		};
		boolean result;
		try {
			result = continuation != null ? R196DamageResults.continueSame(invocation, executor)
					: R196DamageResults.execute(invocation, executor);
		} catch (RuntimeException | Error failure) {
			// execute already restored ACTIVE and closed the token; rethrow unchanged, never complete normally.
			if (lease != null) R196DamageResults.failCompletion(lease, invocation, failure);
			throw failure;
		}
		// Complete only AFTER execute returned, never inside its finally and never while ACTIVE is set.
		if (lease != null && evidenceRecorded[0]) {
			R196DamageResults.completeNative(lease, invocation, evidenceNativeAccepted[0],
					evidenceReturnedProjection[0], evidenceSpan[0]);
		}
		return result;
	}

	/** of:748-752: bracket only this actual hurt write; callbacks/healing after it are outside the bracket. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
	private void mite$actualHealthWrite(LivingEntity self, float health, Operation<Void> original) {
		var invocation = R196DamageResults.currentFor(self);
		float before = self.getHealth();
		original.call(self, health);
		if (invocation != null) R196DamageResults.healthWritten(invocation, before, self.getHealth());
	}

	/** of:755-756 is independent of lost-health and occurs after onEntityDamaged. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;isDeadOrDying()Z", ordinal = 1))
	private boolean mite$destructionDecision(LivingEntity self, Operation<Boolean> original) {
		boolean dead = original.call(self);
		var invocation = R196DamageResults.currentFor(self);
		if (invocation != null && invocation.reachedLivingHelper() && self.getHealth() <= 0.0F)
			invocation.observedResult().setEntityWasDestroyed();
		return dead;
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$countKnockbackResistance(CallbackInfo ci) {
		if (this.mite$knockbackResistantTicks > 0) --this.mite$knockbackResistantTicks;
	}

	@Inject(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"), cancellable = true)
	private void mite$baseBeforeHealthWindow(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		if (!(amount > 0.0F)) return;
		LivingEntity self = (LivingEntity) (Object) this;
		var invocation = R196DamageResults.currentFor(self);
		if (invocation == null) return;
		R196WeakStrike.Frame frame = R196WeakStrike.applicable(self, source);
		var result = invocation.observedResult();
		invocation.admitLivingHelper();
		this.mite$knockBack(source.getEntity(), frame == null ? 1.0F : 0.6F, result);
		// A-410, R196 of.java:700-710: egg damage (no canonical canTakeDamageFromThrownEggs override exists,
		// so every target returns) and knockback-only pearl damage exit after the knockback attempt,
		// before the invulnerability window and health write.
		Entity direct = source.getDirectEntity();
		if (direct instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg
				|| direct instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl) {
			this.mite$weakHelperHandled = true;
			if (result.entityWasNegativelyAffected()) this.mite$negativeKnockbackResult(level, source);
			cir.setReturnValue(result.entityWasNegativelyAffected());
			return;
		}
		// A-411, R196 of.java:704-706: a player-thrown snowball returns after knockback when the target
		// cannot take damage from player-thrown snowballs (default false, nn.java:2920).
		if (direct instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball snowball
				&& snowball.getOwner() instanceof net.minecraft.world.entity.player.Player
				&& !com.mite.content.R196SnowballGate.canTakePlayerSnowball(self)) {
			this.mite$weakHelperHandled = true;
			if (result.entityWasNegativelyAffected()) this.mite$negativeKnockbackResult(level, source);
			cir.setReturnValue(result.entityWasNegativelyAffected());
			return;
		}
		if (frame == null) return;
		this.mite$weakHelperHandled = true;
		if (result.entityWasNegativelyAffected()) this.mite$negativeKnockbackResult(level, source);
		cir.setReturnValue(result.entityWasNegativelyAffected());
	}

	/** The common helper already made the single canonical base attempt, including during hurt resistance. */
	@Inject(method = "dealDefaultKnockback", at = @At("HEAD"), cancellable = true)
	private void mite$noSecondModernBaseKnockback(DamageSource source, float amount, boolean blocked, CallbackInfo ci) { ci.cancel(); }

	@Unique private boolean mite$knockBack(Entity attacker, float amount, R196EntityDamageResult result) {
		if (attacker == null || amount <= 0.0F || this.mite$knockbackResistantTicks > 0) return false;
		LivingEntity self = (LivingEntity) (Object) this;
		double x = attacker.getX() - self.getX(), z = attacker.getZ() - self.getZ();
		while (x * x + z * z < 1.0E-4) {
			x = (Math.random() - Math.random()) * 0.01;
			z = (Math.random() - Math.random()) * 0.01;
		}
		this.mite$r196HurtDirection = (float) (Math.atan2(z, x) * 180.0 / Math.PI) - self.getYRot();
		if (self.getRandom().nextDouble() >= self.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) {
			self.needsSync = true; // 26.3: Entity.hasImpulse 已拆成 needsSync/syncPosition/syncVelocity
			float distance = (float) Math.sqrt(x * x + z * z), force = 0.4F;
			var old = self.getDeltaMovement();
			double mx = old.x / 2.0 - x / distance * force;
			double my = old.y / 2.0 + force;
			double mz = old.z / 2.0 - z / distance * force;
			if (my > 0.4F) my = 0.4F;
			if (!(self instanceof Player)) { mx *= 0.8F; my *= 0.8F; mz *= 0.8F; }
			if (self instanceof MiteEarthElemental) { mx *= 0.4F; my *= 0.4F; mz *= 0.4F; }
			mx *= amount; my *= amount; mz *= amount;
			self.setDeltaMovement(mx, my, mz);
			this.mite$knockbackResistantTicks = 10;
		}
		// of:946-947 marks knockback even when the attribute lottery rejected the velocity change.
		result.setEntityWasKnockedBack();
		return true;
	}

	@Unique private void mite$negativeKnockbackResult(ServerLevel level, DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (this.mite$completelyNewAttack) {
			R196WeakHurtPayload.send(level, self);
			this.playHurtSound(source);
		}
		self.syncVelocity = true;
		self.walkAnimation.setSpeed(1.5F);
		this.mite$r196HurtDirection = 0.0F;
		int oldHurtTime = self.hurtTime, oldHurtDuration = self.hurtDuration;
		self.animateHurt(0.0F);
		self.hurtTime = oldHurtTime;
		self.hurtDuration = oldHurtDuration;
		Entity attacker = source.getEntity();
		if (attacker != null) {
			if (self instanceof Mob mob) MiteDespawnCounter.refresh(mob, -1200);
			if (attacker instanceof Mob mob) MiteDespawnCounter.refresh(mob, -1200);
			if (attacker instanceof LivingEntity living) {
				self.setLastHurtByMob(living);
				((MiteLastHarming) self).mite$setLastHarmingEntity(living);
				if (self instanceof MiteLivestock livestock) livestock.mite$considerFleeing();
			}
			if (attacker instanceof Player player) {
				self.setLastHurtByPlayer(player, 100);
				if (self instanceof Mob mob) MiteDespawnCounter.refresh(mob, -9600);
			}
		}
	}

	// Every real entry that can write this entity's effect table bumps the attempt epoch. The
	// counter records attempts, never successful changes: a rejected add still counts, which can
	// only over-report pollution, never hide it. Normal canonical poison is appended after the
	// close, so these hooks stay quiet inside the measured window.

	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
			at = @At("HEAD"))
	private void mite$r196EffectTableAdd(net.minecraft.world.effect.MobEffectInstance effect,
			net.minecraft.world.entity.Entity source, CallbackInfoReturnable<Boolean> cir) {
		this.mite$arrowPoisonEffectEpoch++;
	}

	@Inject(method = "forceAddEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)V",
			at = @At("HEAD"))
	private void mite$r196EffectTableForceAdd(net.minecraft.world.effect.MobEffectInstance effect,
			net.minecraft.world.entity.Entity source, CallbackInfo ci) {
		this.mite$arrowPoisonEffectEpoch++;
	}

	@Inject(method = "removeEffectNoUpdate(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;",
			at = @At("HEAD"))
	private void mite$r196EffectTableRemove(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,
			CallbackInfoReturnable<net.minecraft.world.effect.MobEffectInstance> cir) {
		this.mite$arrowPoisonEffectEpoch++;
	}

	@Inject(method = "removeAllEffects()Z", at = @At("HEAD"))
	private void mite$r196EffectTableRemoveAll(CallbackInfoReturnable<Boolean> cir) {
		this.mite$arrowPoisonEffectEpoch++;
	}

	@Inject(method = "triggerOnDeathMobEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity$RemovalReason;)V",
			at = @At("HEAD"))
	private void mite$r196EffectTableDeathClear(ServerLevel level, net.minecraft.world.entity.Entity.RemovalReason reason,
			CallbackInfo ci) {
		this.mite$arrowPoisonEffectEpoch++;
	}
}
