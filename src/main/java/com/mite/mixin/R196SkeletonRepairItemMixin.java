package com.mite.mixin;

import com.mite.content.MiteMoveToRepairItemGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237 收口 · B 段：R196 {@code tr:21}
 * {@code this.c.a(4, new EntityAIMoveToRepairItem(this, 1.0F, true));}（**priority 4**）。
 *
 * <p><b>目标类选择</b>：R196 的 {@code tr} 是**一个类**（`forced_skeleton_type` 0/1/2 覆盖 wither 型），
 * 端口对应 `AbstractSkeleton`（`Skeleton` / `WitherSkeleton` / `MiteSkeletonLord` / `MiteAncientSkeletonLord` /
 * `MiteLongdead` 全在其下）⇒ 覆盖集与 R196 的 `tr`（+ 其子类 `EntityBoneLord` / `EntityLongdead`）一致。
 *
 * <p><b>行为事实</b>：`isRepairItem` 在 R196 只有 `sb` 覆写 ⇒ 骷髅恒 false ⇒ 该 goal **永远选不中物品**；
 * 但它每 tick 仍抽 1 次 `nextInt(40)`（cooldown 为 0 时）⇒ **接线是为了同 seed 的 RNG 对齐**，
 * 不是为了让它捡东西。守卫同时钉"恒 false"与"每 tick 1 抽"。**未游戏验证**。
 */
@Mixin(AbstractSkeleton.class)
public class R196SkeletonRepairItemMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$moveToRepairItem(CallbackInfo ci) {
		MiteMoveToRepairItemGoal.install((PathfinderMob) (Object) this, 4); // canonical tr:21 priority 4
	}
}
