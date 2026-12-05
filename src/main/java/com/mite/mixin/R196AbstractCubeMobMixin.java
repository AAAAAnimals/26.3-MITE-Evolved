package com.mite.mixin;

import java.util.Arrays;

import com.mite.content.MiteBlockDissolve;
import com.mite.content.MiteCubeAi;
import com.mite.content.MiteCubeMoveControl;
import com.mite.content.MiteDamageSources;
import com.mite.content.MiteItemDissolve;
import com.mite.content.MiteWetTicks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 凝胶方块族（{@code EntityCubic}/{@code EntityGelatinousCube}，含原版史莱姆 {@code ts}、
 * Jelly/Blob/Ooze/Pudding、岩浆怪 {@code tl}）的**完整行为**注入。
 *
 * <p>R196 移动完全由 {@code EntityCubic.bl():157-267} 直接写 {@code be/bf/bd}
 * （现代 {@code xxa/zza/jumping}）驱动，**没有**现代 goal / {@code MoveControl} 概念。故本 mixin：
 * <ol>
 *   <li>取消 {@code registerGoals()}（清空全部 goal/target goal）；</li>
 *   <li>以 {@link MiteCubeMoveControl} 替换 {@code CubeMobMoveControl}（空 tick，避免覆盖）；</li>
 *   <li>于 {@code tick} HEAD 调用 {@link #mite$r196CubeAi()}（= {@code EntityCubic.bl()} 等价体 +
 *       {@code EntityGelatinousCube.bl/c()} 溶解 + {@code spentTickInLava} 音效）。</li>
 * </ol>
 *
 * <p><b>目标选择</b>（{@code EntityCubic.bl:159-196}）：① {@code findPlayerToAttack(isOoze?32:16)}
 * → ② {@code getClosestVulnerablePlayer(8)} → ③ 凝胶族且非方块进食中：每 20 tick（{@code getTicksExistedWithOffset}）
 * 刷新「最近可溶解物品」与「最近猎物」，缓存 1 tick 组。详见 {@link MiteCubeAi}。
 *
 * <p><b>移动仲裁</b>（{@code EntityCubic.bl:198-266}）：ooze 式移动（物品在 4× XZ 包围盒内 或
 * 头顶 0.25 处与方块碰撞）→ {@code bf=0.25/0.15(×0.65 慢)}；否则落地跳跃 {@code bd=true, be=1-2r, bf=size}；
 * 空中保留上值。移动式映射见 {@code tasks/b-roll8-next-batch-plan.md §C.1}
 * （{@code bg()=0.1F} ↔ 现代 {@code setSpeed(0.1F)}；R196 {@code moveFlying(be,bf,friction)} ↔ 现代 {@code moveRelative}）。
 *
 * <p><b>登记（端口近似）</b>：① {@code tryDespawnEntity:159} ↔ 现代 {@code ServerLevel:436 → Mob.checkDespawn()}（另机制）；
 * ② 客户端不跑本 AI（R196 客户端亦跑 {@code bl()} 做预测）——现代以服务端权威 + 同步为准；
 * ③ {@code EntityCubic.bl:254-266} 的 acid/岩浆怪「接触下方方块」{@code onContactWithAcid} 属另一单元（未接）；
 * ④ {@code b_}/{@code n} 的**接触伤害**（{@code getReachSquared}）属另一单元（现代 {@code AbstractCubeMob} 接触伤害另实现）；
 * ⑤ {@code EntityGelatinousCube:26-55} feeding Byte watcher已同步，落地外门客户端复用该状态。
 */
@Mixin(AbstractCubeMob.class)
public abstract class R196AbstractCubeMobMixin extends net.minecraft.world.entity.AgeableMob {
	protected R196AbstractCubeMobMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.AgeableMob> type,
			Level level) {
		super(type, level);
	}

	/** EntityCubic:402-406 then og:878-909; non-natural callers pass the true spawner origin explicitly. */
	@Override
	public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level,
			net.minecraft.world.entity.EntitySpawnReason reason) {
		if ((Object) this instanceof com.mite.content.MiteGelatinousCube
				&& level instanceof net.minecraft.world.level.ServerLevelAccessor server) {
			boolean fromSpawner = reason == net.minecraft.world.entity.EntitySpawnReason.SPAWNER
					|| this.getAttached(com.mite.content.MiteAttachments.SPAWNER_ORIGIN) != null;
			return com.mite.content.MiteSpawnLight.passesR196SpeciesRules(this, server, true, fromSpawner)
					&& com.mite.content.MiteWorldGenSpawning.passesR196MobSpace(this, server);
		}
		return super.checkSpawnRules(level, reason);
	}

	/** Keep the canonical shallow-water allowance through the modern second pure obstruction query. */
	@Override
	public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) {
		if ((Object) this instanceof com.mite.content.MiteGelatinousCube
				&& level instanceof net.minecraft.world.level.ServerLevelAccessor server) {
			return com.mite.content.MiteWorldGenSpawning.passesR196MobSpace(this, server);
		}
		return super.checkSpawnObstruction(level);
	}
	@Shadow protected abstract void dealDamage(LivingEntity target);

	/**
	 * {@code EntityCubic:305-374}（{@code getReachSquared} + {@code b_}/{@code n} + {@code attackEntityAsMob}）：
	 * 现代 {@code AbstractCubeMob} 的 team/range/SLIME_ATTACK 逻辑整段替换为 canonical 的尺寸相关触及距离 + 视线门。
	 *
	 * <p>结果判定必须取**同一次** hurt 调用的 {@code EntityDamageResult}：{@code EntityCubic:351}
	 * {@code result = target.attackEntityFrom(new Damage(nb.a(this), this.getAttackStrength()))}；
	 * {@code :352} {@code result != null && !result.entityWasDestroyed()}；
	 * {@code :353} {@code result.entityWasNegativelyAffectedButNotDestroyed()} 才进入
	 * {@code :354-367}（凝胶族对玩家背包的 {@code dealDamageToInventory}、Blob 的额外
	 * {@code result.entityLostHealth()} 门 → SLOWNESS 50/5、岩浆怪的 {@code ab.nextInt(10)} 点燃）。
	 * 故致死/被拒/只被治疗的命中**不消耗任何随机数**（岩浆怪），Blob 的缓慢也只在真掉血时下发。
	 * 观测由 W08 载体 {@link com.mite.content.R196HurtObservation} 提供（七位严格 OR + destroyed +
	 * lostHealth，见 {@code EntityDamageResult.java:20-32}）。
	 */
	@Inject(method = "dealDamage", at = @At("HEAD"), cancellable = true)
	private void mite$r196ContactDamage(LivingEntity target, CallbackInfo ci) {
		ci.cancel();
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		boolean prey = MiteCubeAi.isGelatinousCube(self)
				&& (com.mite.content.MitePredation.isTrueAnimal(target)
						|| target instanceof net.minecraft.world.entity.npc.villager.Villager);
		if (!(target instanceof Player) && !prey) return;
		float reach = self.getSize() * 0.6F;
		reach *= self.getSize() == 1 ? 1.1F : self.getSize() == 2 ? 0.9F : 0.7F;
		if (!(self.distanceToSqr(target) <= reach * reach) || !self.hasLineOfSight(target)) return;

		// `EntityCubic:320-330 b_(uf player)`：reach/LoS 门通过即置位 `:322-324`
		// （在 `:326 if (this.onServer()) attackEntityAsMob` 之外 ⇒ 与是否造成伤害无关、不抽随机）。
		// 岩浆怪覆写 `slowsPlayerOnContact()=false`（`tl:146-148`），其余立方系默认 true（`EntityCubic:376-378`）。
		if (target instanceof Player markedPlayer && mite$slowsPlayerOnContact(self)) {
			com.mite.content.MiteGelatinousContact.mark(markedPlayer);
		}

		if (!(self.level() instanceof ServerLevel level)) return;

		target.hurtServer(level, self.damageSources().mobAttack(self),
				(float) self.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
		// Always consume, so a later call can never pair a flag set with the wrong invocation.
		com.mite.content.R196HurtObservation.Observation observation =
				com.mite.content.R196HurtObservation.take(target);
		if (observation == null || observation.entityWasDestroyed()
				|| !observation.entityWasNegativelyAffectedButNotDestroyed()) {
			return;
		}

		// :354 `if (this.isGelatinousCube())` —— :355-358 背包损伤与 :360-362 Blob 缓慢都在这道门内。
		if (MiteCubeAi.isGelatinousCube(self)) {
			// :355-358 玩家 → `dealDamageToInventory(getDamageTypeVsItems(), 0.05F * this.getSize(), this.getAttackStrength(), true)`。
			if (target instanceof Player player && mite$damagePlayerInventory(self, player)) {
				// A-255：canonical `ud:1008-1016` 汇总逐件结果，`damage_occurred` 且伤害源为 pepsin/acid 时
				// 向玩家发**一次** `entityFX(steam_with_hiss)`。
				com.mite.content.MiteEntityFX.steamWithHiss(level, player);
			}

			// :360 `this.isBlob() && result.entityLostHealth()`.
			if (self instanceof com.mite.content.MiteBlob && observation.entityLostHealth()) {
				target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.SLOWNESS, 50, 5));
			}
		}

		// :365 `this.isMagmaCube() && this.ab.nextInt(10) < this.getSize() * 2` → :366 `target.d(size * 3)`
		// (= canonical nn.d(int):618-627 的 ×20+10 与防火附魔缩短，由 MiteMobAttack.ignite 承担).
		if (MiteCubeAi.isMagmaCube(self) && self.getRandom().nextInt(10) < self.getSize() * 2) {
			com.mite.content.MiteMobAttack.ignite(target, self.getSize() * 3);
		}
	}

	/**
	 * canonical {@code uf:2845-2846 → ud:973-1018 takeDamage(damage_source, chance_per_item, amount, include_worn_items)}：
	 * 主背包 36 格（{@code ud:981-990}）与穿戴物 4 格（{@code ud:992-1005}，chance×5）逐**件**先掷
	 * {@code nextFloat() < chance} 再委托单件结算（{@code ud:1020-1072}，端口为
	 * {@link MiteItemDissolve#takeDamageFromCube}）。调用面 {@code EntityCubic:355-358} 传
	 * {@code chance = 0.05F * size}、{@code amount = getAttackStrength() = size * multiplier}（{@code EntityCubic:382-384}）。
	 *
	 * <p>随机数流必须与 canonical 同序：先掷 chance（每件消耗一次），命中后由单件结算再按
	 * 可损伤/非可损伤分支消耗（{@code ud:1044-1055}）；用量为 {@code player.getRandom()}（= canonical {@code nn:54 ab}）。
	 */
	@Unique
	private static boolean mite$damagePlayerInventory(AbstractCubeMob self, Player player) {
		// A-254：canonical 的门是 `this.isGelatinousCube()`（EntityCubic:354），普通宿主 Slime（ts）也成立；
		// 旧实现只接受自定义 MiteGelatinousCube，宿主 Slime 在类型门直接返回。岩浆怪不属凝胶族（tl 直接继承
		// EntityCubic），由调用方 isGelatinousCube 门排除。
		int size = self.getSize();
		boolean acidic = MiteCubeAi.isAcidic(self);
		int amount = size * mite$attackStrengthMultiplier(self);
		float chance = 0.05F * (float) size;
		float wornChance = chance * 5.0F;
		boolean damaged = false;

		// `ud:2 a = new ye[36]` —— 36 格非装备槽（26.3 的 items 列表）。
		for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
			if (!stack.isEmpty()) {
				damaged |= mite$damageInventorySlots(player, stack, acidic, amount, chance);
			}
		}

		// `ud:3 b = new ye[4]` 索引序 **0=靴、1=腿、2=胸、3=头**（{@code of:1279-1293}）。
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.FEET, EquipmentSlot.LEGS,
				EquipmentSlot.CHEST, EquipmentSlot.HEAD }) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				damaged |= mite$damageInventorySlots(player, stack, acidic, amount, wornChance);
			}
		}
		return damaged;
	}

	/** canonical {@code EntityCubic:382-384 getAttackStrength() = size * getAttackStrengthMultiplierForType()}。 */
	@Unique
	private static int mite$attackStrengthMultiplier(AbstractCubeMob self) {
		if (self instanceof com.mite.content.MiteGelatinousCube gelatinous) {
			return gelatinous.attackStrengthMultiplier();
		}
		if (self instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube) {
			return 2; // tl.java:95-98（岩浆怪不属凝胶族，此处仅作完备映射）
		}
		return 1; // ts.java:16-24
	}

	/** {@code ud:983-988 / 996-1003}：逐件掷 chance；上限取 {@code getCount()}（canonical 每轮读 {@code item_stack.b}）。 */
	@Unique
	private static boolean mite$damageInventorySlots(Player player, ItemStack stack, boolean acidic, int amount, float chance) {
		boolean damaged = false;
		for (int unit = 0; unit < stack.getCount(); unit++) {
			if (player.getRandom().nextFloat() < chance) {
				// ud:1008-1016 汇总：任一件返回 true 即 damage_occurred。
				damaged |= MiteItemDissolve.takeDamageFromCube(player, stack, acidic, amount);
			}
		}
		return damaged;
	}

	/**
	 * {@code EntityCubic:376-378 slowsPlayerOnContact() = true}（默认），{@code tl:146-148} 岩浆怪覆写为
	 * {@code false}。26.3 无同义虚方法 ⇒ 以「是否为岩浆怪」表达；{@code Slime}/{@code SulfurCube} 及
	 * MITE 凝胶族（{@code MiteGelatinousCube} 见 `MiteGelatinousCube.java` 继承 {@code Slime}）都落在 true 侧。
	 */
	@Unique
	private static boolean mite$slowsPlayerOnContact(AbstractCubeMob self) {
		return !(self instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube);
	}

	@Inject(method = "push", at = @At("HEAD"))
	private void mite$r196NonPlayerContact(Entity target, CallbackInfo ci) {		if (!(target instanceof Player) && target instanceof LivingEntity living) this.dealDamage(living);
	}

	@Redirect(method = "push", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/monster/cubemob/AbstractCubeMob;dealDamage(Lnet/minecraft/world/entity/LivingEntity;)V"))
	private void mite$r196NoSecondContact(AbstractCubeMob self, LivingEntity target) {
	}

	@Inject(method = "canDealDamage", at = @At("HEAD"), cancellable = true)
	private void mite$r196AllSizesContact(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}

	/** R196 {@code EntityGelatinousCube.dissolving_blocks_info}（64×6 active + extended，均按 canonical 字段次序持久化）。 */
	@Unique
	private final MiteBlockDissolve.Progress mite$dissolving = new MiteBlockDissolve.Progress();

	/** R196 {@code EntityGelatinousCube.ticks_until_next_fizz_sound}。 */
	@Unique
	private int mite$fizzCooldown;

	/** R196 {@code EntityCubic.slimeJumpDelay}。 */
	@Unique
	private int mite$slimeJumpDelay;

	/** R196 {@code EntityCubic.be}（moveStrafing）。 */
	@Unique
	private float mite$be;

	/** R196 {@code EntityCubic.bf}（moveForward）。 */
	@Unique
	private float mite$bf;

	/** EntityGelatinousCube.a/setIsFeeding:26-42; -1/0 byte is synchronized to client landing animation. */
	@Unique
	private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> MITE_FEEDING =
			net.minecraft.network.syncher.SynchedEntityData.defineId(AbstractCubeMob.class,
					net.minecraft.network.syncher.EntityDataSerializers.BYTE);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineFeeding(net.minecraft.network.syncher.SynchedEntityData.Builder builder, CallbackInfo ci) {
		builder.define(MITE_FEEDING, (byte) 0);
	}

	/** R196 {@code EntityGelatinousCube.block_feeding_countdown}。 */
	@Unique
	private int mite$blockFeedingCountdown;

	/** R196 {@code EntityGelatinousCube.item_feeding_countdown}。 */
	@Unique
	private int mite$itemFeedingCountdown;

	/** R196 {@code EntityCubic.last_targetted_item}。 */
	@Unique
	private ItemEntity mite$lastTargettedItem;

	/** R196 {@code EntityCubic.last_targetted_non_player}。 */
	@Unique
	private LivingEntity mite$lastTargettedNonPlayer;

	@Shadow
	protected abstract SoundEvent getJumpSound();

	@Shadow protected abstract net.minecraft.core.particles.ParticleOptions getParticleType();
	@Shadow protected abstract void decreaseSquish();
	@Shadow private boolean wasOnGround;
	@Unique private boolean mite$groundBeforeTick;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$rememberGround(CallbackInfo ci) {
		this.mite$groundBeforeTick = ((AbstractCubeMob) (Object) this).onGround();
	}

	/** EntityCubic.l_:73-108: preserve integer-size loop, float operation order and sound RNG gate. */
	@Inject(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/AgeableMob;tick()V", shift = At.Shift.AFTER), cancellable = true)
	private void mite$r196Landing(CallbackInfo ci) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		boolean special = false;
		if (MiteCubeAi.isOoze(self) && this.mite$groundBeforeTick) {
			self.targetSquish = (float) Math.sin((self.tickCount + self.getId() * 47) / 3.0F) * 0.1F;
			special = true;
		} else if (MiteCubeAi.isGelatinousCube(self) && this.mite$isFeeding()) {
			self.targetSquish = (float) Math.sin((self.tickCount + self.getId() * 47) / 5.0F) * 0.1F;
			special = true;
		} else {
			if (self.onGround() && !this.mite$groundBeforeTick) {
				int size = self.getSize();
				for (int i = 0; i < size * 8; i++) {
					float angle = self.getRandom().nextFloat() * (float) Math.PI * 2.0F;
					float radial = self.getRandom().nextFloat() * 0.5F + 0.5F;
					float dx = net.minecraft.util.Mth.sin(angle) * size * 0.5F * radial;
					float dz = net.minecraft.util.Mth.cos(angle) * size * 0.5F * radial;
					var particle = this.getParticleType();
					if (particle != null) self.level().addParticle(particle, self.getX() + dx,
							self.getBoundingBox().minY, self.getZ() + dz, 0.0, 0.0, 0.0);
				}
				if (size > 2) self.playSound(this.getJumpSound(), 0.2F * size,
						((self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2F + 1.0F) / 0.8F);
				self.targetSquish = -0.5F;
			} else if (!self.onGround() && this.mite$groundBeforeTick) self.targetSquish = 1.0F;
			this.decreaseSquish();
		}
		this.wasOnGround = self.onGround();
		ci.cancel();
	}

	/** R196 无 goal 系统 → 清空 {@code AbstractCubeMob.registerGoals()}。 */
	@Inject(method = "registerGoals", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoGoals(CallbackInfo ci) {
		ci.cancel();
	}

	/**
	 * R196 无 {@code MoveControl} → 以空实现替换；并按 {@code EntityCubic.<init>:11-18} 的**构造期**顺序落地尺寸抽样：
	 * <pre>
	 * int var2 = 1 &lt;&lt; this.ab.nextInt(3);      // :14
	 * this.slimeJumpDelay = this.getJumpDelay(null); // :16（无目标 ⇒ nextInt(81)+40）
	 * this.setSize(var2);                      // :17
	 * </pre>
	 * 现代把尺寸抽样放在 {@code AbstractCubeMob.setSpawnSize}（{@code finalizeSpawn} 内、世界 RNG、另有难度增档），
	 * 与 R196「构造期实体 RNG、出生判定前即定型」不符（A-266），并导致出生空间门按 size=1 判、随后放大（A-267）。
	 * {@code SulfurCube} 为 26.3 新增（R196 无对应生物，且 {@code setSize} 带 baby 副作用）故排除，保持原版行为。
	 */
	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$r196Init(CallbackInfo ci) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		((MobMoveControlAccessor) self).mite$setMoveControl(new MiteCubeMoveControl(self));

		if (self instanceof net.minecraft.world.entity.monster.cubemob.SulfurCube || self.level().isClientSide()) {
			// Size 1 is the synchronized default and is omitted from initial tracking data.
			// Only the server may roll it; the client must keep 1 until a server update arrives.
			return;
		}

		int mite$size = 1 << self.getRandom().nextInt(3); // EntityCubic.<init>:14
		this.mite$slimeJumpDelay = self.getRandom().nextInt(81) + 40; // :16 getJumpDelay(null)
		self.setSize(mite$size, true); // :17
	}

	/** 关掉现代的出生期重抽（{@code finalizeSpawn} → {@code setSpawnSize}），尺寸已在构造期按实体 RNG 定型（A-266）。 */
	@Inject(method = "setSpawnSize", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoSpawnResize(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, CallbackInfo ci) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		if (!(self instanceof net.minecraft.world.entity.monster.cubemob.SulfurCube)) {
			ci.cancel();
		}
	}

	/** R196 {@code EntityGelatinousCube.getJumpDelay:114-117} ／ {@code tl.getJumpDelay}（岩浆怪 20）。 */
	@Inject(method = "getJumpDelay", at = @At("HEAD"), cancellable = true)
	private void mite$r196JumpDelay(CallbackInfoReturnable<Integer> cir) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		cir.setReturnValue(MiteCubeAi.jumpDelay(self, self.getTarget()));
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196CubeTick(CallbackInfo ci) {
		this.mite$r196FluidTick();
		this.mite$r196CubeAi();
	}

	/**
	 * 流体 tick（双端）：canonical 两处**不同**的实现，R196 里它们是两个类，不能混用。
	 *
	 * <ul>
	 *   <li><b>岩浆怪</b>{@code tl.c():124-138}：{@code G()}（= {@code nn:1364-1366} 湿身或中心/头顶受雨）成立时，
	 *       客户端 {@code spawnSteamParticles(ae?10:1)}；服务端 {@code --ticks_until_next_fizz_sound <= 0} 才响
	 *       {@code random.fizz}（0.7 / 1.6+(f-f)*0.4），随后 {@code nextInt(7)+2} 重置冷却，并
	 *       {@code nextInt(ae?4:16)==0} 时受 {@code nb.water} **1.0** 伤害。**不**在岩浆里冒 fizz。</li>
	 *   <li><b>凝胶族</b>{@code EntityGelatinousCube.spentTickInLava:302-314}：在岩浆里时客户端
	 *       {@code spawnSteamParticles(5)+spawnLargeSmokeParticles(5)}；服务端只响 fizz + 重置冷却，
	 *       **没有**水伤判定（此前端口把这段错记成"所有方块族"）。</li>
	 * </ul>
	 *
	 * <p>RNG：两种 fizz 共用 canonical 的 {@code ticks_until_next_fizz_sound} 字段（R196 也是同名同用，
	 * 只是分属两类）；冷却只在该分支成立时才递减（canonical 的 {@code &&} 短路语义）。
	 */
	@Unique
	private void mite$r196FluidTick() {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;

		if (self.isDeadOrDying()) {
			return;
		}

		Level level = self.level();
		RandomSource random = self.getRandom();

		if (MiteCubeAi.isMagmaCube(self)) {
			// canonical tl:125/129 的门是 this.G()（材质水 || 脚部/脚+高度两处列级降水），
			// 内层 tl:126/132 的 10 vs 1 与 nextInt(4) vs nextInt(16) 用 this.ae（= H()，仅材质水）。
			// 宿主 isInWater() 是流体态（会把 waterlogged 算成水），isRainingAt 也不是 abw.F 的列级口径。
			boolean inWater = MiteWetTicks.isInWaterMaterial(self);
			boolean wet = MiteWetTicks.isWet(self);

			if (!wet) {
				return;
			}

			if (level.isClientSide()) {
				this.mite$r196Particles(ParticleTypes.CLOUD, inWater ? 10 : 1, 0.02F);
				return;
			}

			if (--this.mite$fizzCooldown <= 0) {
				level.playSound(null, self.getX(), self.getY(), self.getZ(), com.mite.content.MiteSounds.RANDOM_FIZZ,
						SoundSource.HOSTILE, 0.7F, 1.6F + (random.nextFloat() - random.nextFloat()) * 0.4F);
				this.mite$fizzCooldown = random.nextInt(7) + 2;

				if (random.nextInt(inWater ? 4 : 16) == 0) {
					self.hurtServer((ServerLevel) level, MiteDamageSources.water(level), 1.0F);
				}
			}

			return;
		}

		// EntityGelatinousCube.spentTickInLava:302-314 —— 只有岩浆里才有这段
		if (!self.isInLava()) {
			return;
		}

		if (level.isClientSide()) {
			this.mite$r196Particles(ParticleTypes.CLOUD, 5, 0.02F);
			this.mite$r196Particles(ParticleTypes.LARGE_SMOKE, 5, 0.02F);
			return;
		}

		if (--this.mite$fizzCooldown <= 0) {
			level.playSound(null, self.getX(), self.getY(), self.getZ(), com.mite.content.MiteSounds.RANDOM_FIZZ,
					SoundSource.HOSTILE, 0.7F, 1.6F + (random.nextFloat() - random.nextFloat()) * 0.4F);
			this.mite$fizzCooldown = random.nextInt(7) + 2;
		}
	}

	/**
	 * canonical {@code nn.spawnParticles:669-686}（客户端）：每颗粒子先抽 3 次 {@code nextGaussian()*random_motion}
	 * （仅在 {@code random_motion > 0} 时），再抽 3 次 {@code nextFloat()} 决定位置。
	 * {@code spawnSteamParticles(n)} = {@code explode} + 0.02F；{@code spawnLargeSmokeParticles(n)} = {@code largesmoke}。
	 *
	 * <p>粒子映射（登记）：1.6.4 {@code EnumParticle.explode}（白色蒸汽小团）→ 现代 {@code ParticleTypes.CLOUD}
	 * （与端口 {@code MiteFireElemental} 的同一处理一致）；{@code largesmoke} → {@code LARGE_SMOKE}。
	 */
	@Unique
	private void mite$r196Particles(net.minecraft.core.particles.ParticleOptions kind, int count, float randomMotion) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		Level level = self.level();

		if (!level.isClientSide()) {
			return;
		}

		RandomSource random = self.getRandom();
		float width = self.getBbWidth();
		float height = self.getBbHeight();
		double dx = 0.0;
		double dy = 0.0;
		double dz = 0.0;

		for (int i = 0; i < count; i++) {
			if (randomMotion > 0.0F) {
				dx = random.nextGaussian() * randomMotion;
				dy = random.nextGaussian() * randomMotion;
				dz = random.nextGaussian() * randomMotion;
			}

			level.addParticle(kind,
					self.getX() + random.nextFloat() * width * 2.0F - width,
					self.getY() + random.nextFloat() * height,
					self.getZ() + random.nextFloat() * width * 2.0F - width,
					dx, dy, dz);
		}
	}

	/**
	 * R196 {@code EntityCubic.bl():157-267} 等价体 + {@code EntityGelatinousCube.bl/c} 溶解 +
	 * {@code spentTickInLava}。**仅服务端**（登记见类注）。
	 */
	@Unique
	private void mite$r196CubeAi() {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;

		if (self.level().isClientSide() || self.isDeadOrDying()) {
			return;
		}

		Level level = self.level();
		ServerLevel serverLevel = (ServerLevel) level;
		RandomSource random = self.getRandom();
		boolean gelatinous = MiteCubeAi.isGelatinousCube(self);
		boolean acidic = MiteCubeAi.isAcidic(self);

		// —— EntityGelatinousCube.bl:119-145 / c:329-412：方块溶解 + 物品溶解（仅凝胶族）——
		if (gelatinous) {
			if (this.mite$blockFeedingCountdown > 0) this.mite$setBlockFeeding(this.mite$blockFeedingCountdown - 1);
			if (this.mite$itemFeedingCountdown > 0) this.mite$setItemFeeding(this.mite$itemFeedingCountdown - 1);
			if ((self.tickCount + self.getId() * 47) % 20 == 0) {
				boolean feeding = MiteBlockDissolve.dissolveTick(serverLevel, self, self.getSize(), acidic, this.mite$dissolving);
				this.mite$setBlockFeeding(feeding ? 20 : 0);
				boolean refresh = MiteItemDissolve.dissolveItems(serverLevel, self, acidic);
				this.mite$setItemFeeding(refresh ? 20 : 0);
			}
			if (MiteBlockDissolve.dissolveInstant(serverLevel, self, acidic)) this.mite$setBlockFeeding(20);
		}


		// —— EntityCubic.bl:159-196：三路目标仲裁（canonical 的 var1 为 nn=Entity，物品/玩家/猎物共用一个变量）——
		boolean ooze = MiteCubeAi.isOoze(self);
		Entity target = MiteCubeAi.closestVulnerablePlayer(self, ooze ? 32.0 : 16.0, true);

		if (target == null) {
			target = MiteCubeAi.closestVulnerablePlayer(self, 8.0, false);
		}

		if (target == null && gelatinous && this.mite$blockFeedingCountdown <= 0) {
			if (MiteCubeAi.seeksItems(self)) {
				if ((self.tickCount + self.getId() * 47) % 20 == 0) {
					this.mite$lastTargettedItem = MiteCubeAi.closestDissolvableEntityItem(self, 8.0, true, false);
				}

				ItemEntity item = this.mite$lastTargettedItem;

				if (item != null) {
					if (!item.isRemoved() && MiteCubeAi.itemDissolveHealth(item) > 0) {
						target = item;
					} else {
						this.mite$lastTargettedItem = null;
					}
				}
			}

			if (target == null && this.mite$itemFeedingCountdown <= 0) {
				if ((self.tickCount + self.getId() * 47) % 20 == 0) {
					this.mite$lastTargettedNonPlayer = MiteCubeAi.closestPrey(self, 8.0, false, false);
				}

				LivingEntity prey = this.mite$lastTargettedNonPlayer;

				if (prey != null) {
					if (!prey.isRemoved() && prey.isAlive()) {
						target = prey;
					} else {
						this.mite$lastTargettedNonPlayer = null;
					}
				}
			}
		}

		// —— EntityCubic.bl:198-207 ——
		boolean moveLikeAnOoze = ooze
				|| (gelatinous && target instanceof ItemEntity item
						&& self.getBoundingBox().intersects(MiteCubeAi.scaleXZ(item.getBoundingBox(), 4.0)));
		boolean moveSlowly = false;

		if (!moveLikeAnOoze && gelatinous
				&& !level.noCollision(self, self.getBoundingBox().move(0.0, 0.25, 0.0))) {
			moveLikeAnOoze = true;
			moveSlowly = true;
		}

		if (target != null) {
			self.lookAt(target, 10.0F, 20.0F); // EntityCubic.bl:205-206 a(var1, 10.0F, 20.0F)
		}

		// —— EntityCubic.bl:209-226：凝胶族进食/接触中止 ——
		boolean jump = false;

		if (gelatinous) {
			if (target instanceof Player) {
				this.mite$setBlockFeeding(0);
				this.mite$setItemFeeding(0);
			} else {
				boolean touching = target instanceof ItemEntity touchingItem
						&& self.getBoundingBox().intersects(touchingItem.getBoundingBox());

				if (touching || this.mite$isFeeding()) {
					if (self.onGround()) {
						this.mite$be = 0.0F;

						if (!touching || self.horizontalCollision
								|| self.getBoundingBox().intersects(MiteCubeAi.scaleXZ(target.getBoundingBox(), 0.5))) {
							this.mite$bf = 0.0F;
						}
					}

					this.mite$drive(self, false);
					return;
				}
			}
		}

		// —— EntityCubic.bl:228-252：跳跃 / ooze 式移动 ——
		if (target != null && this.mite$slimeJumpDelay > MiteCubeAi.jumpDelay(self, target)) {
			this.mite$slimeJumpDelay = MiteCubeAi.jumpDelay(self, target);
		}

		if (moveLikeAnOoze) {
			this.mite$be = 0.0F;
			this.mite$bf = target == null ? 0.15F : 0.25F;

			if (moveSlowly) {
				this.mite$bf *= 0.65F;
			}
		} else if (self.onGround() && this.mite$slimeJumpDelay-- <= 0) {
			this.mite$slimeJumpDelay = MiteCubeAi.jumpDelay(self, target);
			jump = true;

			if (self.getSize() > 0) { // EntityCubic.makesSoundOnJump:443-445
				self.playSound(this.getJumpSound(), 0.2F * self.getSize(),
						((random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F) * 0.8F);
			}

			this.mite$be = 1.0F - random.nextFloat() * 2.0F;
			this.mite$bf = 1.0F * self.getSize();
		} else {
			if (self.onGround()) {
				this.mite$be = 0.0F;
				this.mite$bf = 0.0F;
			}
		}

		this.mite$drive(self, jump);
		this.mite$acidContactBelow(self);
	}

	/**
	 * AI-M16：canonical {@code EntityCubic.java:254-266}：onGround 且 (acidic || 岩浆怪) 时，遍历 {@code nn.getBlocksBelow:3035-3058}
	 * （足下一层、AABB 覆盖的 x/z 格），方块顶面与 bb.minY 差 ≤0.01 且上方不是雪层 {@code aqz.aX}(snow, aqz.java:118)
	 * ⇒ {@code onContactWithAcid(TOP,false)}（aqz.java:2452）。
	 */
	@Unique
	private void mite$acidContactBelow(net.minecraft.world.entity.monster.cubemob.AbstractCubeMob self) {
		if (!(self.level() instanceof net.minecraft.server.level.ServerLevel level) || !self.onGround()) return;
		if (!(MiteCubeAi.isAcidic(self) || self instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube)) return;
		net.minecraft.world.phys.AABB bb = self.getBoundingBox();
		int minX = net.minecraft.util.Mth.floor(bb.minX), maxX = net.minecraft.util.Mth.floor(bb.maxX);
		int minZ = net.minecraft.util.Mth.floor(bb.minZ), maxZ = net.minecraft.util.Mth.floor(bb.maxZ);
		int y = net.minecraft.util.Mth.floor(bb.minY) - 1; // nn.java:3044 getFootBlockPosY()-1
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
				net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
				if (state.isAir()) continue; // nn.java:3051 block != null
				net.minecraft.world.phys.shapes.VoxelShape shape = state.getCollisionShape(level, pos);
				double maxY = shape.isEmpty() ? 0.0 : shape.max(net.minecraft.core.Direction.Axis.Y);
				if (!(bb.minY - y - maxY > 0.01)
						&& !level.getBlockState(pos.above()).is(net.minecraft.world.level.block.Blocks.SNOW)) {
					com.mite.content.MiteBlockDissolve.onContactWithAcid(level, pos, net.minecraft.core.Direction.UP, false);
				}
			}
		}
	}

	/** R196 {@code of.l_:2141-2144}：{@code be *= 0.98F; bf *= 0.98F;} 后写回现代输入。 */
	@Unique
	private void mite$drive(AbstractCubeMob self, boolean jump) {
		this.mite$be *= 0.98F;
		this.mite$bf *= 0.98F;
		self.setSpeed(0.1F); // R196 of.bg():1821-1823 = bf() ? bp : 0.1F（bf() 恒 false）
		self.setXxa(this.mite$be);
		self.setZza(this.mite$bf);

		if (jump) {
			// R196 `bd = true` 由 `of.l_` 在同 tick 内直接消费；26.3 的 `jumping` 字段会被
			// `JumpControl.tick()`（serverAiStep 内）用挂起标志覆写，故必须先用 `jump()` 登记挂起，
			// 否则 tick HEAD 写的 `setJumping(true)` 随即被清成 false ⇒ 立方体永不起跳。
			self.getJumpControl().jump();
		}
	}

	/** R196 {@code EntityGelatinousCube.updateIsFeedingFlag:40-42}。 */
	@Unique
	private boolean mite$isFeeding() {
		return this.entityData.get(MITE_FEEDING) != 0;
	}

	@Unique
	private void mite$refreshFeeding() {
		this.entityData.set(MITE_FEEDING,
				(byte) (this.mite$blockFeedingCountdown > 0 || this.mite$itemFeedingCountdown > 0 ? -1 : 0));
	}

	@Unique
	private void mite$setBlockFeeding(int countdown) {
		this.mite$blockFeedingCountdown = net.minecraft.util.Mth.clamp(countdown, 0, 20);
		this.mite$refreshFeeding();
	}

	@Unique
	private void mite$setItemFeeding(int countdown) {
		this.mite$itemFeedingCountdown = net.minecraft.util.Mth.clamp(countdown, 0, 20);
		this.mite$refreshFeeding();
	}

	/**
	 * R196 {@code EntityCubic.breathesAir():451-454} = false（凝胶方块不需空气 ⇒ 水中不窒息）——
	 * 全族（含原版史莱姆/岩浆怪）。映射现代 {@code LivingEntity.canBreatheUnderwater}（取反作溺水门）。
	 * 26.3 {@code Slime}/{@code AbstractCubeMob} 未覆写 ⇒ 默认会溺水 ⇒ 此处补上。
	 */
	public boolean canBreatheUnderwater() {
		return true;
	}

	/**
	 * R196 {@code EntityCubic.getSoundVolume(String):433-436} = {@code 0.2F * getSize()}
	 * （现代 {@code AbstractCubeMob.getSoundVolume():279-281} = {@code 0.4F * getSize()}）→ 覆写为 R196 值。
	 */
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getSoundVolume", at = @At("RETURN"))
	private float mite$r196CubeSoundVolume(float original) {
		return 0.2F * ((AbstractCubeMob) (Object) this).getSize();
	}

	/**
	 * R196 {@code EntityCubic.makesSoundOnLand():447-449} = {@code getSize() > 2}——现代 {@code AbstractCubeMob.tick:139}
	 * 对所有尺寸落地均放 squish 音 ⇒ 尺寸 ≤2 时不播放。
	 *
	 * <p><b>target owner 必须写 {@code AbstractCubeMob}</b>：26.3 字节码里该调用是
	 * {@code AbstractCubeMob.tick()} 内的 {@code invokevirtual}（javac 按接收者静态类型发指令）。
	 */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/monster/cubemob/AbstractCubeMob;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
	private void mite$r196LandSound(AbstractCubeMob self, SoundEvent sound, float volume, float pitch) {
		if (((AbstractCubeMob) (Object) this).getSize() > 2) {
			self.playSound(sound, volume, pitch);
		}
	}

	/** R196 {@code EntityGelatinousCube.b(by):59-73}：持久化 {@code dissolving_blocks_info}。 */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveDissolving(ValueOutput output, CallbackInfo ci) {
		output.store("dissolving_blocks_info", com.mojang.serialization.Codec.INT_STREAM,
				Arrays.stream(this.mite$dissolving.active));
		if (!this.mite$dissolving.extended.isEmpty()) {
			int[] flat = new int[this.mite$dissolving.extended.size() * 6];
			int i = 0;
			for (int[] info : this.mite$dissolving.extended) for (int field : info) flat[i++] = field;
			output.store("extended_dissolving_blocks_info", com.mojang.serialization.Codec.INT_STREAM, Arrays.stream(flat));
		}
	}

	/** R196 {@code EntityGelatinousCube.a(by):76-108}。 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readDissolving(ValueInput input, CallbackInfo ci) {
		input.read("dissolving_blocks_info", com.mojang.serialization.Codec.INT_STREAM).ifPresent(stream -> {
			int[] flat = stream.toArray();
			this.mite$dissolving.active = flat.length < 384 ? Arrays.copyOf(flat, 384) : flat;
		});
		input.read("extended_dissolving_blocks_info", com.mojang.serialization.Codec.INT_STREAM).ifPresent(stream -> {
			int[] flat = stream.toArray();
			for (int i = 0; i < flat.length / 6; i++) this.mite$dissolving.extended.add(Arrays.copyOfRange(flat, i * 6, i * 6 + 6));
		});
	}
}
