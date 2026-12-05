package com.mite.mixin;

import com.mite.content.MiteVillageData;
import com.mite.content.MiteVillageManager;
import com.mite.content.MiteVillageRuntime;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民声望的**增减点**（声望只用于铁傀儡敌对判定与价格无关，见 {@code rj.d}）。
 *
 * <pre>
 * ub.b(of attacker):207-223     // of.b(of) = setLastAttackTarget
 *    if (bp != null &amp;&amp; attacker != null) {
 *       bp.a(attacker);                                   // rj.a(of)：登记近期村民
 *       if (attacker instanceof uf) {                     // 玩家
 *          byte delta = this.g_() ? -3 : -1;              // 幼年 -3、成年 -1
 *          bp.a(((uf)attacker).c_(), delta);              // rj.a(String,int) → clamp [-30,10]
 *       }
 *    }
 * ub.a(nb damageSource):226-244
 *    if (bp != null) {
 *       responsible = damageSource.getResponsibleEntity();
 *       if (responsible instanceof uf) bp.a(((uf)responsible).c_(), -2);      // 玩家 → -2
 *       else if (responsible instanceof th) bp.h();                          // 铁傀儡/无归属 → rj.h()
 *       else if (responsible == null) { closestPlayer(16) != null → bp.h(); }
 *    }
 * </pre>
 *
 * <p>注入落点为 {@code LivingEntity}（{@code setLastHurtByMob}/{@code hurtServer} 均声明于该类）→
 * **以 {@code instanceof Villager} 门限定**，且本 mixin **不使用 {@code @Unique} 字段**（避免影响非村民实例）。
 * 村庄按 R196 的半径 32 现查（等价于 R196 缓存的 {@code bp}）。
 *
 * <p>rj.h writes the effect timer; pz:76 reads rj.i before breeding. The death branches
 * below record this timer and MiteVillagerDoorBreedGoal consumes the 3600-tick gate.
 */
@Mixin(LivingEntity.class)
public class R196VillagerReputationMixin {
	/** R196 {@code ub.b(of):207-223}（被打）。 */
	@Inject(method = "setLastHurtByMob", at = @At("TAIL"))
	private void mite$r196VillagerAttacked(LivingEntity attacker, CallbackInfo ci) {
		if (!((Object) this instanceof Villager self) || attacker == null) {
			return;
		}

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		MiteVillageRuntime village = nearestVillage(level, self);

		if (village == null) {
			return;
		}

		village.trackFellow(attacker); // ub:210 registers the actual attacker.

		if (attacker instanceof Player player) {
			int delta = self.isBaby() ? -3 : -1;
			String name = player.getGameProfile().name();
			village.addReputation(name, delta);
		}
	}

	/** The direct bare-hand diagnosis is handled by PlayerAttackMixin; other R196 hit feedback remains here. */
	@Inject(method = "resolveMobResponsibleForDamage", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;setLastHurtByMob(Lnet/minecraft/world/entity/LivingEntity;)V",
			shift = At.Shift.AFTER))
	private void mite$villagerHitFeedback(DamageSource source, CallbackInfo ci) {
		if (!((Object) this instanceof Villager villager) || !(villager.level() instanceof ServerLevel level)
				|| !(source.getEntity() instanceof Player player) || !villager.isAlive()) {
			return;
		}
		if (source.getDirectEntity() == player && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
				&& player.getMainHandItem().isEmpty()) {
			return;
		} else if (nearestVillage(level, villager) != null) {
			level.broadcastEntityEvent(villager, net.minecraft.world.entity.EntityEvent.VILLAGER_ANGRY);
		}
	}

	/**
	 * R196 {@code ub.a(nb):226-244}（onDeath 一次性回调，不是每次受击）：
	 * 玩家 → −2；{@code var2 instanceof th} → {@code bp.h()}；{@code var2 == null} 且 16 格内有玩家 → {@code bp.h()}。
	 *
	 * <p>{@code th} 族判定见 {@link com.mite.content.MiteR196ThTargets#isThTarget}（canonical {@code th.java:1}
	 * 的实现者 = {@code EntityCubic}/{@code EntityHellhound}/{@code sk}/{@code tj}/{@code tm} 即怪物族）；
	 * **铁傀儡 {@code sd} 不实现 {@code th}**（{@code sd.java:1 extends rv}，{@code rv.java:1 implements nl} 而非
	 * {@code th}），故旧版 {@code instanceof IronGolem} 是错误映射，已改为 th 族判定。
	 */
	@Inject(method = "die", at = @At("HEAD"))
	private void mite$r196VillagerHurt(DamageSource source, CallbackInfo ci) {
		if (!((Object) this instanceof Villager self) || !(self.level() instanceof ServerLevel level)) {
			return;
		}

		MiteVillageRuntime village = nearestVillage(level, self);

		if (village == null) {
			return;
		}

		Entity responsible = source.getEntity();

		if (responsible instanceof Player player) {
			String name = player.getGameProfile().name();
			village.addReputation(name, -2);
		} else if (responsible instanceof LivingEntity living && com.mite.content.MiteR196ThTargets.isThTarget(living)
				|| responsible == null && level.getNearestPlayer(self.getX(), self.getY(), self.getZ(), 16.0, false) != null) {
			village.markEffectsApplied();
		}
	}

	private static MiteVillageRuntime nearestVillage(ServerLevel level, Villager self) {
		MiteVillageManager manager = MiteVillageData.get(level).manager();
		return manager.nearestVillage(self.blockPosition().getX(), self.blockPosition().getY(),
				self.blockPosition().getZ(), 32);
	}
}
