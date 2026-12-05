package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;

/**
 * R196 「被近战攻击」反伤门（{@code og.java:1688-1712} 的基类实现），抽成静态方法供两处共用：
 *
 * <ol>
 *   <li>{@code R196SpawnBonusMixin}（{@code Mob.onMeleeAttacked} 的注入，覆盖所有 mob 血统）；</li>
 *   <li>{@link MiteGelatinousCube}（{@code EntityGelatinousCube.java:421-430} 的覆写：先
 *       {@code super.onMeleeAttacked(...)} 即本门，再处理手持物品腐蚀）。</li>
 * </ol>
 *
 * <p>canonical 原文（逐行）：
 *
 * <pre>
 * og:1690  super.onMeleeAttacked(attacker, result);
 * og:1691  if (!attacker.isHoldingItemThatPreventsHandDamage()) {
 * og:1692    float chance_of_back_damage = 0.0F;
 * og:1693    float amount_of_back_damage = 1.0F;
 * og:1694-1698  if (this instanceof EntityCubic) { chance = 1.0F; amount = getAttackStrengthMultiplierForType(); }
 * og:1700-1706  if (!(this instanceof EntityFireElemental) &amp;&amp; !(this instanceof td)) {
 *                 if (this.getTarget() == attacker &amp;&amp; !attacker.canOnlyPerformWeakStrike()) chance = 0.125F;
 *               } else { chance = 1.0F; }
 * og:1708  if (this.ab.nextFloat() &lt; chance_of_back_damage) {
 * og:1709    attacker.attackEntityFrom(new Damage(nb.a(this).setHandDamage(), amount_of_back_damage));
 * </pre>
 *
 * <p>几个必须保留的细节：第 4 条与第 5 条是**两个独立的 if**（立方族若同时命中第 5 条，chance 会被覆写成
 * 0.125F，不能写成 else-if）；第 6 条的随机是**受击者自己**（{@code this.ab}）的；第 7 条的伤害源加害实体是
 * **受击者自己**（{@code nb.a(this)}），与 {@code MiteDamageSources.handDamage(level, self)} 一致。
 *
 * <p>族身份映射：{@code EntityCubic} ⇒ {@link MiteGelatinousCube}；{@code EntityFireElemental} ⇒
 * {@link MiteFireElemental}；{@code td} ⇒ {@link Blaze}（{@code td.java:1 extends tm}）。
 *
 * <p>调用点范围：canonical 唯一调用点是 {@code uf.java:1224}（玩家近战）。非玩家来源不进入本方法体，
 * 因此也不抽随机，序列不受影响。
 */
public final class MiteMeleeAttackGate {
	private MiteMeleeAttackGate() {
	}

	/**
	 * 施加 {@code og.java:1688-1712} 的反伤门。
	 *
	 * @param self     受击者（canonical 的 {@code this}），其随机源被抽一次
	 * @param attacker 攻击者（canonical 恒为玩家）
	 */
	public static void apply(Mob self, LivingEntity attacker) {
		if (!(self.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		if (!(attacker instanceof Player player)) {
			return;
		}
		if (R196WeakStrike.preventsHandDamage(player)) {
			return;
		}
		float chanceOfBackDamage = 0.0F;
		float amountOfBackDamage = 1.0F;
		// A-253：canonical `this instanceof EntityCubic` —— 是**整个立方族**（EntityCubic 的实体血统），
		// 不只是自定义凝胶：宿主 Slime（ts）与 MagmaCube（tl）同样命中，概率 1、伤害 = 种类倍率。
		if (self instanceof net.minecraft.world.entity.monster.cubemob.AbstractCubeMob cube) {
			chanceOfBackDamage = 1.0F;
			amountOfBackDamage = attackStrengthMultiplier(cube);
		}
		boolean fireOrTd = self instanceof MiteFireElemental || self instanceof Blaze;
		if (!fireOrTd) {
			if (self.getTarget() == attacker && !R196WeakStrike.weak(player)) {
				chanceOfBackDamage = 0.125F;
			}
		} else {
			chanceOfBackDamage = 1.0F;
		}
		if (self.getRandom().nextFloat() < chanceOfBackDamage) {
			attacker.hurtServer(serverLevel, MiteDamageSources.handDamage(self.level(), self), amountOfBackDamage);
		}

		// A-252：EntityGelatinousCube.onMeleeAttacked:421-430 —— 凝胶族（ts/EntityBlob/自定义）在基类门之后，
		// 若攻击者是玩家且手里有物，再对该手持物做一次 `takeDamage(held, getDamageTypeVsItems(),
		// getAttackStrengthMultiplierForType())`，返回真才播 steam_with_hiss。普通宿主 Slime 不是自定义类，
		// 上面那条分支覆盖不到它，故在这里补上（pepsin、倍率 1，与 ts.java:16-24 一致）；岩浆怪 tl 不继承
		// EntityGelatinousCube ⇒ 无此回调，排除。
		// 注意：26.3 的 MagmaCube 与 Slime 是 AbstractCubeMob 的并列子类（互不继承），故岩浆怪用 self 判。
		if (self instanceof net.minecraft.world.entity.monster.cubemob.Slime slime
				&& !(slime instanceof MiteGelatinousCube)
				&& !(self instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube)) {
			var held = player.getMainHandItem();
			if (!held.isEmpty()
					&& MiteItemDissolve.takeDamageFromCube(player, held, MiteCubeAi.isAcidic(slime), 1)) {
				MiteEntityFX.steamWithHiss(serverLevel, player);
			}
		}
	}

	/** canonical {@code getAttackStrengthMultiplierForType()}：Jelly/Blob/Ooze/Pudding 见各自覆写，岩浆怪 2，史莱姆 1。 */
	private static int attackStrengthMultiplier(net.minecraft.world.entity.monster.cubemob.AbstractCubeMob cube) {
		if (cube instanceof MiteGelatinousCube gelatinous) {
			return gelatinous.attackStrengthMultiplier();
		}
		if (cube instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube) {
			return 2; // tl.java:95-98
		}
		return 1; // ts.java:16-24 / EntityCubic 默认
	}
}
