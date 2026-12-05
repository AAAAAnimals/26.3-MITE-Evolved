package com.mite.mixin;

import com.mite.content.MiteMoon;
import com.mite.content.MiteWitchAlly;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 狼的「玩家敌对」机制（canonical {@code sf}）——**女巫狼批次**（GM roll14 11:0x 批准）。
 *
 * <p><b>canonical 全链</b>（详见 {@code tasks/b-roll14b-wolf-witch-ally-forensics.md}）：
 * <ul>
 *   <li>状态：{@code is_witch_ally}（`sf:11`，NBT `:103/:115`）、{@code hostile_to_players}（`sf:9`，DataWatcher；NBT `:102/:114`）、
 *       {@code target_countdown}（`sf:10`，NBT `:101/:113`，clamp 0..800）；</li>
 *   <li>{@code sf:36}（构造期）{@code EntityAITargetIfHostileToPlayers(this, Player, 0, true)} ⇒ **chance 0 + 视线检查**地把玩家设为目标；</li>
 *   <li>{@code sf:171-173} 女巫盟友 ⇒ 恒敌对；{@code sf:180-192} 倒计时归零 ⇒ 清目标 + 解除敌对；</li>
 *   <li>{@code sf:201-203} 血月 + 成年 ⇒ 敌对；{@code sf:301-303} {@code startTargetCountdown() = 800 + nextInt(100) - nextInt(100)}；</li>
 *   <li>{@code sf:550} 可否 despawn 的 {@code !is_witch_ally && …}（端口见 {@link R196WolfDespawnMixin}）；</li>
 *   <li>{@code tv:189} {@code wolf.setWitchAlly()}（端口置位点 = {@code WitchSummonWolvesMixin}）。</li>
 * </ul>
 *
 * <p><b>承载取舍（不近似）</b>：R196 的 {@code EntityAITargetIfHostileToPlayers} 在端口以
 * <b>{@code NearestAttackableTargetGoal(this, Player.class, 0, true, false, 谓词)}</b> 复刻 ——
 * {@code randomInterval = reducedTickDelay(0) = 0} ⇒ **无随机门**（= R196 {@code chance 0}）、
 * {@code mustSee = true}（= R196 {@code shouldCheckSight}）、范围 = {@code followDistance}（= followRange）、
 * 谓词 = {@code isHostileToPlayers() || is_witch_ally}（= R196 该 AI 的 {@code a()} 门），
 * 优先级 **3**（= R196 {@code sf:36 this.d.a(3, …)}）。
 * 现代 {@code Wolf} 自带的「通用愤怒」goal（{@code Wolf.java:145}，谓词 {@code isAngryAt}）**不受影响/不叠加**。
 *
 * <p><b>登记（O-137 已落）</b>：{@code sf:193-199} {@code isAttacking} 同步、{@code sf:306-315} 命中续期与
 * {@code sf:316-330} 的 {@code setTarget} 覆写已由 {@link R196WolfRenewalMixin} 承载；<b>本单（O-140）补</b>
 * {@code sf:193-199} 的 {@code isAttacking} 同步（本文件 tick 尾部）+ {@code sf:587-589 looksAngry()} +
 * {@code sf:581-585 onFleeing()} 的最小等价（见 {@link #mite$onFleeing}）。
 *
 * <p><b>登记（适配）</b>：{@code looksAngry()} 的消费点（canonical {@code sf:120} 外观/音、
 * {@code sf:133} 嗥叫门、{@code sf:397} 交互门、{@code sf:468} 头部姿态）在端口**未接线**（现代 Wolf 的
 * 愤怒外观走 {@code Wolf.isAngry()}，与 R196 的 {@code is_attacking} 不是同一状态）⇒ 仅保留状态与访问器。
 */
@Mixin(Wolf.class)
public abstract class R196WolfHostilityMixin extends net.minecraft.world.entity.TamableAnimal implements MiteWitchAlly, com.mite.content.MiteLongDistanceSound {
	protected R196WolfHostilityMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.TamableAnimal> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}

	/** sf.a(Damage):282-290: immediate source, before armor/absorption; null is unscaled. */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mite$r196DamageAmount(float amount, ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, float originalAmount) {
		var immediate = source.getDirectEntity();
		return immediate != null && !(immediate instanceof Player)
				&& !(immediate instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow)
				? (amount + 1.0F) / 2.0F : amount;
	}

	/**
	 * {@code sf:289-296} — canonical never stands the wolf up unconditionally: it stores
	 * {@code EntityDamageResult result = super.attackEntityFrom(damage);} (`sf:289`), returns
	 * untouched on a null result (`sf:290-292`), and only then calls {@code this.bp.a(false)} when
	 * {@code result.entityWasNegativelyAffected()} (`sf:294-296`). That predicate includes the
	 * destroyed bit (`EntityDamageResult.java:20-28`), so a killing blow also clears the sit order.
	 *
	 * <p>26.3 clears it <b>before</b> any damage is applied, unconditionally:
	 * {@code reference/mc-26.3-src/net/minecraft/world/entity/animal/wolf/Wolf.java:405}
	 * {@code this.setOrderedToSit(false);} sits above {@code :406 return super.hurtServer(...)}.
	 * That write is suppressed here and re-issued at RETURN from the frozen
	 * {@link com.mite.content.R196HurtObservation} observation of this very call (published by
	 * {@code R196WeakStrikeTargetMixin:225-235} around the {@code LivingEntity.hurtServer} body that
	 * {@code Wolf.hurtServer} delegates to). Bytecode owner of the intercepted invoke is
	 * {@code Wolf}: {@code Wolf.class} constant pool {@code #760 = Methodref #4.#761 //
	 * net/minecraft/world/entity/animal/wolf/Wolf.setOrderedToSit:(Z)V}, used three times in the class,
	 * only instruction 13 of {@code hurtServer} matches the {@code method} scope below.
	 */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
			method = "hurtServer",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/animal/wolf/Wolf;setOrderedToSit(Z)V"))
	private void mite$suppressUnconditionalSitClear(Wolf self, boolean sitting,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		// Deliberately not forwarded: the canonical order comes from the damage result, see below.
		this.mite$sitClearSuppressed = true;
	}

	/** True only while the current {@code hurtServer} call actually reached {@code Wolf.java:405}. */
	@Unique private boolean mite$sitClearSuppressed;

	/**
	 * {@code sf:294-296} {@code if (result.entityWasNegativelyAffected()) { this.bp.a(false); }}:
	 * destroyed counts, a null/rejected result leaves the sit order alone.
	 */
	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$clearSitOnlyOnNegativeResult(ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, float amount,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		boolean suppressed = this.mite$sitClearSuppressed;
		this.mite$sitClearSuppressed = false;
		Wolf self = (Wolf) (Object) this;
		// peek, not take: another consumer of this same hurt call (e.g. the hellhound breath roll on a
		// wolf prey) must still find the observation; begin() invalidates it on the next hurt anyway.
		com.mite.content.R196HurtObservation.Observation observation =
				com.mite.content.R196HurtObservation.peek(self);
		if (suppressed && observation != null && observation.entityWasNegativelyAffected()) {
			self.setOrderedToSit(false);
		}
	}

	/** of:2521; EntityDireWolf:61; EntityHellhound:50. No Animal nextInt(3). */
	@Override
	protected int getBaseExperienceReward(ServerLevel level) {
		return (Object) this instanceof com.mite.content.MiteHellhound ? 15
				: (Object) this instanceof com.mite.content.MiteDireWolf ? 10 : 5;
	}

	/** sf:132-148, of:1524-1526; Hellhound override returns null before any random call. */
	@Override
	public com.mite.content.MiteLongDistanceSound.Sound mite$getLongDistanceSound() {
		if ((Object) this instanceof com.mite.content.MiteHellhound) return null;
		if (MiteMoon.isDaytime(this.level()) || this.mite$isAttacking()
				|| ((com.mite.content.MiteLivestock) this).mite$isFleeing()) return null;
		if (this.getRandom().nextFloat() >= 0.04F
				|| !com.mite.content.MiteOutdoors.isOutdoors(this.level(), this.blockPosition())) return null;
		float volume = this.isBaby() ? 0.2F : 0.4F;
		float pitch = (this.getRandom().nextFloat() - this.getRandom().nextFloat()) * 0.2F
				+ (this.isBaby() ? 1.5F : 1.0F);
		return new com.mite.content.MiteLongDistanceSound.Sound(com.mite.content.MiteSounds.MOB_WOLF_HOWL, volume, pitch);
	}

	/** canonical {@code sf:11}。 */
	@Unique
	private boolean mite$isWitchAlly;
	/** canonical {@code sf:9}（DataWatcher byte；端口为等价服务端状态）。 */
	@Unique
	private boolean mite$hostileToPlayers;
	/** canonical {@code sf:10}（clamp 0..800）。 */
	@Unique
	private int mite$targetCountdown;

	@Override
	public void mite$setWitchAlly() {
		this.mite$isWitchAlly = true;
	}

	@Override
	public boolean mite$isWitchAlly() {
		return this.mite$isWitchAlly;
	}

	@Override
	public boolean mite$isHostileToPlayers() {
		return (Object) this instanceof com.mite.content.MiteHellhound || this.mite$hostileToPlayers;
	}

	@Override
	public void mite$setHostileToPlayers(boolean value) {
		this.mite$hostileToPlayers = value;
	}

	@Override
	public int mite$getTargetCountdown() {
		return this.mite$targetCountdown;
	}

	@Override
	public void mite$setTargetCountdown(int value) {
		this.mite$targetCountdown = Mth.clamp(value, 0, 800);   // sf:66-72（clamp 0..800）
	}

	@Override
	public void mite$startTargetCountdown() {
		Wolf self = (Wolf) (Object) this;
		this.mite$setTargetCountdown(800 + self.getRandom().nextInt(100) - self.getRandom().nextInt(100));   // sf:301-303
	}

	/** canonical {@code sf:16 is_attacking}；{@code sf:193-199} 每 tick 由「是否有目标」同步。 */
	@Unique
	private boolean mite$attacking;

	@Override
	public boolean mite$isAttacking() {
		return this.mite$attacking;
	}

	/** canonical {@code sf:481-488 setIsAttacking(boolean)}（服务端；canonical 变更时同步 DataWatcher）。 */
	@Override
	public void mite$setIsAttacking(boolean value) {
		this.mite$attacking = value;
	}

	/** canonical {@code sf:587-589}：{@code isAttacking() && !isTamed() || isHostileToPlayers()}。 */
	@Override
	public boolean mite$looksAngry() {
		Wolf self = (Wolf) (Object) this;
		return this.mite$attacking && !self.isTame() || this.mite$isHostileToPlayers();
	}

	/** sf:581-585; MiteLivestockFleeGoal calls this after successful path commitment (:42-55). */
	@Override
	public void mite$onFleeing() {
		this.mite$setHostileToPlayers(false);    // sf:583
		((Wolf) (Object) this).setTarget(null);  // sf:584 `this.d(null)`
	}

	/**
	 * {@code sf:36}：目标 AI 注册（优先级 3）——谓词 = R196 该 AI 的 {@code a()} 门
	 * （{@code isHostileToPlayers() || is_witch_ally}），{@code randomInterval = 0}、{@code mustSee = true}。
	 */
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196HostilePlayerTargetGoal(CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;
		R196MobTargetSelectorAccessor accessor = (R196MobTargetSelectorAccessor) (Object) self;
		accessor.mite$targetSelector().addGoal(3, new com.mite.content.MiteNearestAttackableTargetGoal<>(self, Player.class, 0, true, false,
				(entity, level) -> ((MiteWitchAlly) (Object) self).mite$isHostileToPlayers()
						|| ((MiteWitchAlly) (Object) self).mite$isWitchAlly()));
	}

	/** NBT：canonical {@code sf:101-103}（`target_countdown` / `hostile_to_players` / `is_witch_ally`）。 */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveHostilityState(ValueOutput output, CallbackInfo ci) {
		output.putInt("target_countdown", this.mite$getTargetCountdown());
		output.putBoolean("hostile_to_players", this.mite$isHostileToPlayers());
		output.putBoolean("is_witch_ally", this.mite$isWitchAlly);
	}

	/** NBT：canonical {@code sf:113-115}。 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadHostilityState(ValueInput input, CallbackInfo ci) {
		this.mite$setTargetCountdown(input.getIntOr("target_countdown", 0));
		this.mite$setHostileToPlayers(input.getBooleanOr("hostile_to_players", false));
		this.mite$isWitchAlly = input.getBooleanOr("is_witch_ally", false);
	}

	/**
	 * {@code sf:171-173} + `:180-192` + `:201-203`（服务端 tick）：
	 * ① 女巫盟友 ⇒ 恒敌对；② 倒计时递减、**归零 ⇒ 清目标 + 解除敌对**（canonical 用**递减后**的局部值判定）；
	 * ③ 血月 + 成年 ⇒ 敌对。
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196HostilityTick(CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		// sf:171-173
		if (this.mite$isWitchAlly) {
			this.mite$setHostileToPlayers(true);
		}

		// sf:180-192（局部递减后判定，canonical 同式）
		int targetCountdown = this.mite$getTargetCountdown();

		if (targetCountdown > 0) {
			this.mite$setTargetCountdown(--targetCountdown);
		}

		if (targetCountdown == 0) {
			if (self.getTarget() != null) {
				self.setTarget(null);   // sf:188 this.d(null)
			}

			this.mite$setHostileToPlayers(false);
		}

		// sf:201-203（血月 ⇒ 成年狼敌对；R196 `world.isBloodMoon(true)` ⇒ exclusivelyAtNight=true）
		if (!self.isTame() && MiteMoon.isFrenzied(level)) { // sf:201 / abw:2340-2345: Overworld only
			this.mite$setHostileToPlayers(true);
		}

		// sf:193-199：`this.m() == null` ⇒ is_attacking=false；否则 ⇒ true（canonical 用变更门判断）
		if (self.getTarget() == null) {
			if (this.mite$attacking) {
				this.mite$setIsAttacking(false);
			}
		} else if (!this.mite$attacking) {
			this.mite$setIsAttacking(true);
		}

		// onFleeing is committed by MiteLivestockFleeGoal only after finding a path.
		// A decision without a path must not clear hostility or the target (canonical :42-55).
	}
}
