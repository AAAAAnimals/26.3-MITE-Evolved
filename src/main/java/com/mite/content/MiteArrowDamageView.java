package com.mite.content;

/**
 * 只读视图：26.3 的 {@code AbstractArrow.baseDamage}（canonical {@code uh.av}，箭的伤害值）是私有字段
 * （{@code reference/mc-26.3-src/net/minecraft/world/entity/projectile/arrow/AbstractArrow.java:74}
 * {@code private double baseDamage = 2.0;}），公开接口只有写入口
 * {@code setBaseDamage(double)}（同文件 :673-675），**没有 getter**。
 *
 * <p>本接口**不是 mixin**（不在 {@code mite.mixins.json} 中登记，也不需要登记）：由
 * {@code com.mite.mixin.ArrowHitDamageMixin}（{@code @Mixin(AbstractArrow.class)}）通过
 * {@code @Shadow} 实现，任何持有 {@code AbstractArrow} 的地方可安全转型读取字段原值。
 * 迁移自 R196 的只读访问（{@code uh.av} 的读取点：{@code tr:261-264}、{@code uh:349/362}），
 * 只读、不写、不消耗随机数。
 */
public interface MiteArrowDamageView {
	/** @return 当前 {@code baseDamage}（canonical {@code uh.av}）；只读，无副作用。 */
	double mite$baseDamage();
}
