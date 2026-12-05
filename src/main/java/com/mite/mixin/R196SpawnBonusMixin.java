package com.mite.mixin;

import com.mite.content.MiteSpawnBonus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.entity.SpawnGroupData;

/**
 * 把宿主 {@code Mob.finalizeSpawn} 的出生加成改回 canonical（R196）语义。
 *
 * <p>canonical：{@code reference/MITE-R196-verified-src/og.java:1116-1119} —— 一次
 * {@code getRandom().nextGaussian() * 0.05D} 写 FOLLOW_RANGE 的 {@code ADD_MULTIPLIED_BASE}，
 * 无 {@code hasModifier} 门、无 {@code triangle}、无左手抽签。
 *
 * <p>宿主：{@code reference/mc-26.3-src/net/minecraft/world/entity/Mob.java:1078-1091}
 * <pre>
 * 1081  RandomSource random = level.getRandom();                       // 世界 RNG
 * 1082  AttributeInstance followRange = ... FOLLOW_RANGE ...;
 * 1083  if (!followRange.hasModifier(RANDOM_SPAWN_BONUS_ID)) {
 * 1085     ... random.triangle(0.0, 0.11485000000000001) ...          // 两次世界随机
 * 1087  }
 * 1089  this.setLeftHanded(random.nextFloat() &lt; 0.05F);               // 第三次世界随机
 * </pre>
 *
 * <p>本 mixin 两处抵消：
 * <ol>
 *   <li>{@code HEAD} 先调 {@link MiteSpawnBonus#applyR196(Mob)}，用同 id 修饰符写入 canonical 值
 *       ⇒ 宿主 {@code :1083} 判真、跳过 {@code triangle}（世界 RNG 零消耗）；</li>
 *   <li>{@code @Redirect} 宿主 {@code :1089} 的 {@code nextFloat()} 常量返回 {@code 1.0F}
 *       且<b>不调用</b>原方法 ⇒ {@code setLeftHanded(false)} 且零抽取（canonical 无该抽签）。</li>
 * </ol>
 *
 * <p>与 {@code ZombieAdultStateMixin}（同为 {@code finalizeSpawn} HEAD cancellable）并存时，
 * 两点 HEAD 的执行序不可依赖 ⇒ 走取消路径的实现方必须<b>显式调用一次</b>
 * {@link MiteSpawnBonus#applyR196(Mob)}，不得指望本 mixin 先跑。
 */
@Mixin(Mob.class)
public abstract class R196SpawnBonusMixin implements com.mite.content.R196MeleeAttacked {
	@Inject(method = "finalizeSpawn", at = @At("HEAD"))
	private void mite$r196SpawnBonus(CallbackInfoReturnable<SpawnGroupData> cir) {
		MiteSpawnBonus.applyR196((Mob) (Object) this);
	}

	/**
	 * 宿主 {@code finalizeSpawn} 里唯一的 {@code RandomSource.nextFloat()} 是左手抽签
	 * （{@code Mob.java:1089}）；canonical 没有这一步，返回 1.0F 即 {@code setLeftHanded(false)}。
	 */
	@Redirect(
			method = "finalizeSpawn",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"),
			require = 1)
	private float mite$r196NoLeftHandedDraw(RandomSource random) {
		return 1.0F;
	}

	/**
	 * 受击者侧反手伤手：canonical {@code og.java:1689-1712} 的逐行移植（{@code og} 即 R196 的 Mob 基类，
	 * 其基类 {@code nn.java:2981} 为空实现；全域唯一覆写是 {@code EntityGelatinousCube.java:422-430}，
	 * 且它第一句就 {@code super.onMeleeAttacked(...)} ⇒ 基底必须先实现，再让立方体族叠加手持物损耗）。
	 *
	 * <p>逐要素对照：
	 * <ol>
	 *   <li>{@code og:1691} {@code if (!attacker.isHoldingItemThatPreventsHandDamage())} ⇔
	 *       {@code !R196WeakStrike.preventsHandDamage(player)}（canonical {@code of.java:2545-2548}）；</li>
	 *   <li>{@code og:1692-1693} {@code chance_of_back_damage = 0.0F}、{@code amount_of_back_damage = 1.0F}；</li>
	 *   <li>{@code og:1694-1698} {@code this instanceof EntityCubic} ⇒ {@code chance = 1.0F}、
	 *       {@code amount = getAttackStrengthMultiplierForType()}；</li>
	 *   <li>{@code og:1700-1706} 非「火元素 / td」时：若 {@code getTarget() == attacker} 且攻击者
	 *       不是弱击（{@code uf.java:2744-2745} ⇔ {@code R196WeakStrike.weak}）则 {@code chance = 0.125F}；
	 *       火元素/{@code td} 时 {@code chance = 1.0F}。**注意这是两个独立的 if**：立方体族若同时命中
	 *       第 4 条，{@code chance} 会被覆写为 0.125F（canonical 原文如此，不能写成 else-if）；</li>
	 *   <li>{@code og:1708} 无论 {@code chance} 是否为 0 都抽一次**受击者自己的**随机；</li>
	 *   <li>{@code og:1709} 命中则 {@code attacker.attackEntityFrom(new Damage(nb.a(this).setHandDamage(), amount))}
	 *       ⇒ {@code attacker.hurtServer(serverLevel, MiteDamageSources.handDamage(level, this), amount)}
	 *       （伤害源的「加害实体」是**受击者自己**，与 canonical {@code nb.a(this)} 一致）。</li>
	 * </ol>
	 *
	 * <p>族身份映射：{@code EntityCubic} ⇒ {@code com.mite.content.MiteGelatinousCube}；
	 * {@code EntityFireElemental} ⇒ {@code com.mite.content.MiteFireElemental}；
	 * {@code td} ⇒ {@code net.minecraft.world.entity.monster.Blaze}（canonical {@code td.java:1 extends tm}，
	 * 三处音效为 {@code mob.blaze.breathe/hit/death}）。
	 *
	 * <p>调用点范围：canonical 唯一调用点是 {@code uf.java:1224}（玩家近战），端口对应
	 * {@code PlayerAttackMixin} 的 {@code hurtOrSimulate} 包装 ⇒ 形参恒为 {@code Player}；
	 * 非玩家来源不进入本方法体（不抽随机，序列不受影响）。
	 */
	@Override
	public void mite$onMeleeAttacked(net.minecraft.world.entity.LivingEntity attacker, boolean harmed, float damage) {
		// 实现已抽到 com.mite.content.MiteMeleeAttackGate：与 MiteGelatinousCube 的覆写共用同一份
		// canonical og:1688-1712，避免两处副本分叉。
		com.mite.content.MiteMeleeAttackGate.apply((Mob) (Object) this, attacker);
	}
}
