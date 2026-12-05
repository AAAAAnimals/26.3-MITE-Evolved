package com.mite.mixin;

import com.mite.content.MiteRandomWanderGoal;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 登记 R196 骷髅的 {@code po} 游荡 goal（canonical {@code tr.java:15}：{@code this.c.a(3, new po(this, 1.0));}，O-243 第 3 条）。
 *
 * <p>{@code tr} = 骷髅基类；端口用现代 {@link AbstractSkeleton} + mixin ⇒ 在 {@code registerGoals} 末尾按**优先位 3、速度 1.0**
 * 追加 {@link MiteRandomWanderGoal}（与 canonical {@code tr:15} 一致；现代自带的 {@code WaterAvoidingRandomStrollGoal}
 * 保持原位，对应 canonical {@code tr:16} 的 {@code qm(this, 0.75)}）。
 *
 * <p>登记：canonical 的 {@code this.a instanceof tr && !((tr)this.a).avoidsSunlight()} 门（{@code po:32-34}）——端口
 * {@code AbstractSkeleton} 无 {@code avoidsSunlight()} 布尔（现代以「白天着火」表达）⇒ 由 goal 的 {@code isOnFire()} 门近似，
 * 未做类型判断（见 {@link MiteRandomWanderGoal} 类注释「登记 5」）。
 */
@Mixin(AbstractSkeleton.class)
public abstract class R196SkeletonWanderMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196SkeletonWander(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		((MobGoalSelectorAccessor) self).mite$goalSelector().addGoal(3, new MiteRandomWanderGoal(self, 1.0));

		// F-0393（修复指南 E 组）：canonical tr.java:13-18 的 goal 表里没有现代的
		// RestrictSunGoal(2) / FleeSunGoal(3) / AvoidEntityGoal(Wolf,3) 这三项；
		// R196 的「避光」由 tr 自身字段语义表达（见 MiteRandomWanderGoal 的 isOnFire 门），
		// 也不是「躲狼」。这里整族移除，保留 tr 真正需要的游荡/凝视/环视。
		var goals = ((MobGoalSelectorAccessor) self).mite$goalSelector();
		goals.removeAllGoals(goal -> {
			String name = goal.getClass().getSimpleName();
			return name.equals("RestrictSunGoal") || name.equals("FleeSunGoal") || name.equals("AvoidEntityGoal");
		});

		if (self instanceof net.minecraft.world.entity.monster.skeleton.Skeleton || self instanceof com.mite.content.MiteLongdead) {
			// AI-U05/06/07/08（2026-11-11）：canonical tr.java:13-19 —— pp(1)、qp(2)、qm(5,0.75)、px(6,8)、ql(6)、qx(false)(1)。
			// 现代 AbstractSkeleton.registerGoals:80-83 的 WaterAvoidingRandomStroll(1.0)/LookAtPlayer/RandomLookAround/HurtByTarget 移除。
			goals.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal
					|| goal instanceof net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
					|| goal instanceof net.minecraft.world.entity.ai.goal.RandomLookAroundGoal);
			net.minecraft.world.entity.PathfinderMob pm = (net.minecraft.world.entity.PathfinderMob) self;
			goals.addGoal(1, new net.minecraft.world.entity.ai.goal.FloatGoal(self));         // tr.java:13 pp
			goals.addGoal(2, new com.mite.content.MiteR196RestrictSunGoal(self));            // tr.java:14 qp
			goals.addGoal(5, new com.mite.content.MiteR196WanderGoal(pm, 0.75));             // tr.java:16 qm(0.75)
			goals.addGoal(6, new com.mite.content.W07R196GoalSupport.LookPlayer(pm, 8.0F));  // tr.java:17 px
			goals.addGoal(6, new com.mite.content.MiteR196LookAroundGoal(self));             // tr.java:18 ql
			var tgt = ((MobGoalSelectorAccessor) self).mite$targetSelector();
			tgt.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal);
			tgt.addGoal(1, new com.mite.content.W07R196GoalSupport.Retaliate(pm, false));    // tr.java:19 qx(false)
			var targets = ((MobGoalSelectorAccessor) self).mite$targetSelector();
			targets.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<?>);
			targets.addGoal(2, new com.mite.content.MiteNearestAttackableTargetGoal<>(self,
					net.minecraft.world.entity.player.Player.class, 0, true, false, null)); // tr:20 qy(uf,0,true)
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private com.mite.content.MiteMeleeAttackGoal mite$canonicalMelee;

	/** tr:6, bT: melee player pursuit uses qa at 1.2 with no modern 20-tick start gate. */
	@Inject(method = "reassessWeaponGoal", at = @At("TAIL"))
	private void mite$r196MeleePursuit(CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		if (self.level().isClientSide() || !(self instanceof net.minecraft.world.entity.monster.skeleton.Skeleton
				|| self instanceof com.mite.content.MiteLongdead)) return;
		var goals = ((MobGoalSelectorAccessor) self).mite$goalSelector();
		goals.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal
				|| goal == this.mite$canonicalMelee);
		if (!(self.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem)) {
			if (this.mite$canonicalMelee == null) this.mite$canonicalMelee = new com.mite.content.MiteMeleeAttackGoal(
					self, net.minecraft.world.entity.player.Player.class, 1.2, false);
			goals.addGoal(4, this.mite$canonicalMelee);
		}
	}
}
