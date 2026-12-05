package com.mite.mixin;

import com.mite.content.MiteDisarmState;
import com.mite.content.MiteEnchantments;
import com.mite.content.MiteMobAttack;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 玩家近战 {@code uf.q(nn):1184-1252}（= {@code attackTargetEntityWithCurrentItem}）中
 * **伤害投递前后**的附魔/液体时序。
 *
 * <p>canonical 顺序（{@code uf:1184-1252}）：
 * <pre>
 * damage = calcRawMeleeDamageVs(target);          // :1144-1182（含液体减半，末步）
 * if (damage &lt;= 0.0F) return;                     // :1189-1190 —— 之后的一切都不发生
 * knockback/fire_aspect 计算 → 点燃 1s（:1196-1207）
 * 卸武（:1209-1220，服务端/目标持物/og）
 * target.attackEntityFrom(new Damage(...setFireAspect), damage)   // :1222
 * target.onMeleeAttacked(this, result)                            // :1223
 * if (target_was_harmed) { stun(:1225-1230) → vampiric(:1232) → 击退 → 暴击耗食 → … }
 * </pre>
 *
 * <p>本 mixin 在**同一个** {@code hurtOrSimulate} 调用点完成三件事，使「门 / 卸武 / 投递 / 负面结果回调」
 * 共用同一个 {@code damage} 值（口径统一，不再有 raw 与 final 两段门）：
 * <ol>
 *   <li>液体减半（{@code uf:1176-1178}，canonical {@code calcRawMeleeDamageVs} 的**最后一步**，
 *       在 {@code damage += enchantment_modifiers} 之后 ⇒ 必须作用于**投递值**）；</li>
 *   <li>{@code damage <= 0 → return}（{@code uf:1189-1190}）；</li>
 *   <li>卸武（{@code uf:1209-1220}，投递前）；投递后**立即**（击退等现代后处理之前）做 stun → vampiric
 *       （{@code uf:1225-1232}）。</li>
 * </ol>
 *
 * <p>火附魔预点火也在本 WrapOperation 内、卸武之前完成；命中后的燃烧和饥饿在
 * attack RETURN 收尾（现代击退/持物后处理之后）。R196AttackHungerMixin 仅屏蔽现代重复耗食，
 * 不再对 hurtOrSimulate 使用竞争 Redirect。受击实体的 R196MeleeAttacked 子类覆盖仍需逐类验证。
 *
 * <p>{@code target_was_harmed} 口径按 {@code EntityDamageResult.entityWasNegativelyAffected():20-28} 的**六项析取**
 * 在投递前后快照复原（击退/掉血/死亡/持物掉耐久/持物消失/盔甲掉耐久/盔甲消失），不再用 {@code hurtOrSimulate}
 * 的布尔；布尔只作「是否被接受」的前置（现代 {@code hurtServer:1179-1189/1219-1222} 的四类拒绝）。
 */
@Mixin(Player.class)
public class PlayerAttackMixin {
	@Unique private static final EquipmentSlot[] MITE$ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	@Unique private boolean mite$targetWasHarmed;
	@Unique private boolean mite$attemptedPositiveMelee;
	@Unique private boolean mite$preIgnited;
	@Unique private int mite$fireAspect;

	/** R196 {@code uf:1222} 的 {@code damage}（近战最终伤害）——供 vampiric 使用。 */
	@Unique private float mite$meleeDamage;

	// EntityDamageResult 快照（投递前）。
	@Unique private boolean mite$wasAlive;
	@Unique private float mite$healthBefore;
	@Unique private int mite$heldDamageBefore;
	@Unique private boolean mite$heldWasEmpty;
	@Unique private int mite$armorDamageBefore;
	@Unique private int mite$armorCountBefore;
	@Unique private double mite$moveSqrBefore;

	/** Read-only diagnosis follows the accepted melee input, even when the strike deals no damage. */
	@Inject(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onAttack()V"))
	private void mite$showVillagerBreedReadiness(Entity target, CallbackInfo ci) {
		Player attacker = (Player) (Object) this;
		if (attacker.level() instanceof ServerLevel level
				&& attacker.getMainHandItem().isEmpty()
				&& !attacker.isAutoSpinAttack()
				&& target instanceof net.minecraft.world.entity.npc.villager.Villager villager
				&& com.mite.content.MiteVillagerDoorBreedGoal.canBreedNow(level, villager)) {
			level.broadcastEntityEvent(villager, com.mite.content.MiteVillageVillager.BREED_READY_EVENT);
		}
	}

	/** Reset per attempt; no unsupported bare-hand self-damage or random draw. */
	@Inject(method = "attack", at = @At("HEAD"))
	private void mite$resetAttackResult(Entity target, CallbackInfo ci) {
		this.mite$targetWasHarmed = false;
		this.mite$attemptedPositiveMelee = false;
		this.mite$preIgnited = false;
		this.mite$fireAspect = 0;
		this.mite$meleeDamage = 0.0F;
	}

	/**
	 * R196 {@code uf:1189-1232}：门 → 卸武 → 伤害投递 → （负面时）stun → vampiric。
	 *
	 * <p>之所以全部收在 {@code hurtOrSimulate} 这一个调用点上：现代 {@code Player.attack} 的
	 * {@code totalDamage}（{@code baseDamage + magicBoost}）正是 canonical {@code calcRawMeleeDamageVs} 的返回值，
	 * 而切换点之间 modern 还会插入 {@code getAttackDamageBonus}/{@code 1.5x 暴击}——全乘性 ⇒ 与 canonical
	 * 的「暴击→等级→银/棒」次序等价。故此处见到的 {@code damage} 就是 canonical 的 {@code damage}。
	 */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$r196MeleeResult(Entity target, net.minecraft.world.damagesource.DamageSource source,
			float damage, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
		// R196 uf:1176-1178（calcRawMeleeDamageVs 末步，`damage += enchantment_modifiers` 之后）：
		//   if (suspended_in_liquid && damage > 1.0F) damage = 1.0F + (damage - 1.0F) * 0.5F;
		if (this.mite$suspendedInLiquid() && damage > 1.0F) {
			damage = 1.0F + (damage - 1.0F) * 0.5F;
		}

		this.mite$meleeDamage = damage;

		// R196 uf:1189-1190：`if (damage <= 0.0F) return;` —— 击退/点燃/卸武/伤害投递全不发生。
		// （canonical 此路静默返回；现代因 wasHurt=false 会播 PLAYER_ATTACK_NODAMAGE 音，属现代独有，不改。）
		if (damage <= 0.0F) {
			return false;
		}

		this.mite$attemptedPositiveMelee = true;
		Player player = (Player) (Object) this;
		this.mite$fireAspect = MiteEnchantments.itemLevel(player.getMainHandItem(), "minecraft:fire_aspect");
		// uf:1204-1207 precedes disarming, damage and all post-hit effects.
		if (this.mite$fireAspect > 0 && target instanceof LivingEntity living
				&& !living.fireImmune() && !living.isOnFire()) {
			living.igniteForTicks(30);
			this.mite$preIgnited = true;
		}
		if (this.mite$fireAspect > 0) {
			source = com.mite.content.MiteDamageImmunity.withFireAspect(source);
		}
		this.mite$disarming(target); // uf:1209-1220：投递前卸武

		// 卸武之后再快照：canonical 的 EntityDamageResult 由 attackEntityFrom 内部创建（此时持物已被卸下），
		// 故本次卸武不得计入 `entity_held_item_was_destroyed`。
		this.mite$snapshotBefore(target);

		boolean result = original.call(target, source, damage);

		this.mite$targetWasHarmed = this.mite$negativelyAffected(target, result);

		// R196 uf:1223：`target.onMeleeAttacked(this, result)`——**无论是否伤害到**都调用，
		// 位置在 attackEntityFrom 之后、stun/vampiric 之前。受击者侧覆盖见 R196MeleeAttacked。
		if (target instanceof LivingEntity victim && victim instanceof com.mite.content.R196MeleeAttacked hook) {
			hook.mite$onMeleeAttacked((Player) (Object) this, this.mite$targetWasHarmed, damage);
		}

		if (this.mite$targetWasHarmed) {
			// uf:1223-1232：`target.onMeleeAttacked(...)` 之后、击退（现代在 hurt 返回后做）之前。
			this.mite$stunAndVampiric(target);
		}

		return result;
	}

	/** uf:1278-1289: finish AFTER stun/vampiric, knockback and weapon interaction. */
	@Inject(method = "attack", at = @At("RETURN"))
	private void mite$finishMelee(Entity target, CallbackInfo ci) {
		if (!this.mite$attemptedPositiveMelee) {
			return;
		}
		// uf:1269 -> ye.a -> yc:698-728: only a harmful player melee hit, yc.f item RNG.
		Player player = (Player)(Object)this;
		ItemStack improvised = player.getMainHandItem();
		if (this.mite$targetWasHarmed && target instanceof LivingEntity && !player.isCreative()
				&& !player.level().isClientSide() && (improvised.is(net.minecraft.world.item.Items.STICK)
				|| improvised.is(net.minecraft.world.item.Items.BONE))) {
			int bound = improvised.is(net.minecraft.world.item.Items.STICK) ? 50 : 100;
			if (com.mite.content.MiteR196ItemRandom.RANDOM.nextInt(bound) == 0) {
				player.onEquippedItemBroken(improvised, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
				improvised.shrink(1);
			}
		}
		if (target instanceof LivingEntity living) {
			if (this.mite$fireAspect > 0 && this.mite$targetWasHarmed && !living.fireImmune()) {
				// EntityFireProtectionMixin reduces this duration exactly once.
				living.igniteForTicks(this.mite$fireAspect * 80 + 10);
			} else if (this.mite$preIgnited) {
				living.clearFire();
			}
		}
		// Positive attempted damage costs hunger even when the victim refused it.
		com.mite.food.MiteActivityHunger.add((Player) (Object) this, 0.3F);
		this.mite$attemptedPositiveMelee = false;
	}

	/**
	 * R196 {@code nn.isSuspendedInLiquid():2688-2693}：
	 * {@code if (o != null || F) return false; return (H()||J()) && getBlockRestingOn(0.2F) == null;}。
	 *
	 * <p>{@code getBlockRestingOn(0.2F)} 的 canonical 实现自身以 {@code onGround && vehicle == null} 为前置
	 * （{@code nn} 支撑查询），而本方法已排除 {@code onGround} ⇒ 该支撑查询**恒为 null**，可略。
	 * 与 {@code com.mite.content.MiteProjectileFlight.r196IsSuspendedInLiquid} 同一结论（不要用现代
	 * {@code getOnPos()} 探测，那会引入 canonical 没有的支撑门）。
	 */
	@Unique
	private boolean mite$suspendedInLiquid() {
		Player self = (Player) (Object) this;
		return !self.isPassenger() && !self.onGround() && (self.isInWater() || self.isInLava());
	}

	/** 投递前快照，供 {@link #mite$negativelyAffected} 复原 {@code EntityDamageResult} 的六项析取。 */
	@Unique
	private void mite$snapshotBefore(Entity target) {
		this.mite$wasAlive = target.isAlive();
		this.mite$moveSqrBefore = target.getDeltaMovement().horizontalDistanceSqr();

		if (!(target instanceof LivingEntity living)) {
			this.mite$healthBefore = 0.0F;
			this.mite$heldDamageBefore = 0;
			this.mite$heldWasEmpty = true;
			this.mite$armorDamageBefore = 0;
			this.mite$armorCountBefore = 0;
			return;
		}

		ItemStack held = living.getMainHandItem();
		this.mite$healthBefore = living.getHealth();
		this.mite$heldDamageBefore = held.getDamageValue();
		this.mite$heldWasEmpty = held.isEmpty();
		this.mite$armorDamageBefore = 0;
		this.mite$armorCountBefore = 0;

		for (EquipmentSlot slot : MITE$ARMOR_SLOTS) {
			ItemStack stack = living.getItemBySlot(slot);

			if (!stack.isEmpty()) {
				this.mite$armorDamageBefore += stack.getDamageValue();
				this.mite$armorCountBefore++;
			}
		}
	}

	/**
	 * R196 {@code EntityDamageResult.entityWasNegativelyAffected():20-28} =
	 * {@code entity_was_knocked_back || entity_lost_health || entity_was_destroyed
	 * || entity_held_item_lost_durability || entity_held_item_was_destroyed
	 * || entity_armor_lost_durability || entity_armor_was_destroyed}。
	 *
	 * <p>{@code accepted} 只作前置：现代 {@code hurtServer:1179-1189}（无敌/已死/火焰免疫）与
	 * {@code :1219-1222}（冷却内更小伤害）返回 {@code false} 时 canonical 同样不可能产生上述任一状态变化。
	 */
	@Unique
	private boolean mite$negativelyAffected(Entity target, boolean accepted) {
		if (!accepted) {
			return false;
		}

		// entity_was_knocked_back：现代 dealDefaultKnockback（hurtServer:1250-1252）与 causeExtraKnockback
		// 都会改水平速度；canonical 的同名标志在击退被施加时置位。
		if (target.getDeltaMovement().horizontalDistanceSqr() > this.mite$moveSqrBefore + 1.0E-4D) {
			return true;
		}

		// entity_was_destroyed
		if (this.mite$wasAlive && !target.isAlive()) {
			return true;
		}

		if (!(target instanceof LivingEntity living)) {
			return false;
		}

		// entity_lost_health
		if (living.getHealth() < this.mite$healthBefore) {
			return true;
		}

		// entity_held_item_lost_durability / entity_held_item_was_destroyed
		ItemStack held = living.getMainHandItem();

		if (!held.isEmpty() && held.getDamageValue() > this.mite$heldDamageBefore) {
			return true;
		}

		if (!this.mite$heldWasEmpty && held.isEmpty()) {
			return true;
		}

		// entity_armor_lost_durability / entity_armor_was_destroyed
		int armorDamage = 0;
		int armorCount = 0;

		for (EquipmentSlot slot : MITE$ARMOR_SLOTS) {
			ItemStack stack = living.getItemBySlot(slot);

			if (!stack.isEmpty()) {
				armorDamage += stack.getDamageValue();
				armorCount++;
			}
		}

		return armorDamage > this.mite$armorDamageBefore || armorCount < this.mite$armorCountBefore;
	}

	/** R196 uf:1209-1220 disarming（在伤害结算前抽取）。 */
	@Unique
	private void mite$disarming(Entity target) {
		Player self = (Player) (Object) this;

		if (!(self.level() instanceof ServerLevel level) || !(target instanceof LivingEntity living)) {
			return;
		}

		ItemStack held = living.getMainHandItem();

		if (!held.isEmpty()
				&& self.getRandom().nextFloat() < MiteEnchantments.levelFraction(self.getMainHandItem(), "mite:disarming", 5)
				&& living instanceof Mob mob) {
			mob.spawnAtLocation(level, held.copy(), mob.getBbHeight() / 2.0F);
			mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			MiteDisarmState.disarm(mob, 40); // uf:1218 `ticks_disarmed = 40`
		}
	}

	/** R196 uf:1225-1232：stun（抽取用 {@code Math.random}）→ vampiric 治疗。 */
	@Unique
	private void mite$stunAndVampiric(Entity target) {
		Player self = (Player) (Object) this;

		if (!(self.level() instanceof ServerLevel level) || !(target instanceof LivingEntity living)) {
			return;
		}

		int stunning = MiteEnchantments.itemLevel(self.getMainHandItem(), "mite:stun");

		if (stunning > Math.random() * 10.0) {
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, stunning * 50, stunning * 5), self);
		}

		// uf:1232 uses raw melee damage; tm:95 instead passes the target's health loss.
		MiteMobAttack.applyVampiric(level, self, living, this.mite$meleeDamage);
	}
}
