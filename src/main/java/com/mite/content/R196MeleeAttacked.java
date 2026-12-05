package com.mite.content;

import net.minecraft.world.entity.LivingEntity;

/**
 * R196 {@code nn.onMeleeAttacked(of attacker, EntityDamageResult result)} 的受击者回调入口。
 *
 * <p>canonical 调用点：{@code uf.q(nn):1223}——紧接 {@code target.attackEntityFrom(...)} 之后、
 * {@code if (target_was_harmed) { stun → vampiric → … }} 之前，对**每次**近战命中都调用（无论是否造成伤害）。
 *
 * <p>canonical 覆盖链：
 * <ul>
 *   <li>{@code nn.onMeleeAttacked}：空实现（基类）；</li>
 *   <li>{@code of.onMeleeAttacked:1688-1712}（{@code og}/{@code EntityLivingBase}）：反手伤手——攻击者未持
 *       「防止手部受伤」的物品时，按 {@code chance_of_back_damage}（默认 0；{@code EntityCubic} 与
 *       火元素/{@code td} 为 1.0；目标正以该攻击者为 target 且攻击者非弱击时为 0.125）抽一次
 *       {@code this.ab.nextFloat()}，命中则 {@code attacker.attackEntityFrom(new Damage(nb.a(this).setHandDamage(), amount))}；</li>
 *   <li>各子类另有覆盖（如 {@code EntityGelatinousCube.onMeleeAttacked:421-430} 的手持物损耗）。</li>
 * </ul>
 *
 * <p><b>本接口只提供调用点与分发</b>：canonical 的基类实现需要「物品是否防止手伤」
 * （{@code yc.preventsHandDamage()}，端口侧见 {@code R196WeakStrike} 内部的同类判定）、
 * {@code td}/{@code EntityFireElemental}/{@code EntityCubic} 的族身份，以及**受击者自己的**
 * {@code RandomSource}（顺序敏感，不能用攻击者的随机）。这些属实体族 owner 范围，故在各自实体类里
 * {@code implements R196MeleeAttacked} 后覆盖本方法，逐项引用 canonical 行号实现。
 */
public interface R196MeleeAttacked {
	/**
	 * @param attacker 近战攻击者（canonical 形参类型 {@code of}）
	 * @param harmed   本次投递后受击者是否「负面受影响」（canonical
	 *                 {@code EntityDamageResult.entityWasNegativelyAffected():20-28}）
	 * @param damage   投递的伤害值（canonical {@code uf:1189} 的门通过后的 {@code damage}，含液体减半）
	 */
	void mite$onMeleeAttacked(LivingEntity attacker, boolean harmed, float damage);
}
