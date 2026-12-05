package com.mite.mixin;

import net.minecraft.world.entity.animal.Animal;

import org.spongepowered.asm.mixin.Mixin;

/**
 * O-298 / F-0769：本类原先在 {@code LivingEntity.hurtServer} 上注入示警（覆盖所有 Animal）。
 *
 * <p><b>已收窄</b>：注入体迁到 {@code R196AnimalFleeWarningMixin}（{@code @Mixin(Animal.class)}），范围限定
 * canonical {@code rp}（{@code EntityLivestock.java:344-349}）与 {@code rs}（{@code rs.java:1445-1449}）
 * 这两族，即只有真正覆写了 {@code considerFleeing} 的类才示警。本类保留为空壳仅为维持
 * {@code mite.mixins.json} 的既有条目不失效（该配置由主窗独占），不再注入任何方法。
 *
 * <p><b>未游戏验证</b>（{@code runtime=NOT_TESTED}）。
 */
@Mixin(Animal.class)
public abstract class R196LivestockHurtWarnMixin {
}