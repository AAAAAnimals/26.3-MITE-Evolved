package com.mite.mixin;

import com.mite.content.MiteR196WanderBackToSpawnGoal;
import com.mite.content.MiteR196WitchRoamingGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Witch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-246 B.2/B.3 的注册接线：canonical {@code tv.java:44-45} 给女巫挂
 * {@code EntityAIWanderBackToSpawnPoint(this, 1.0F, true)} 与 {@code EntityAIWitchRoaming(this)}，**都在优先级 3**。
 *
 * <p>女巫的出生点由 {@code MiteSpawnPoint} 提供（{@code MiteSpawnPointSetMixin} 已持久化 spawn_x/y/z）；
 * 若该实体没有出生点，两个 goal 的 {@code canUse()} 都会自行返回 false（不猜默认值）。
 */
@Mixin(Witch.class)
public class R196WitchSpawnGoalsMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196WitchSpawnGoals(CallbackInfo ci) {
		Witch self = (Witch) (Object) this;

        PathfinderMob mob = self;

        var targets = ((MobGoalSelectorAccessor) mob).mite$targetSelector();
        // tv:42-43 owns the entire target selector; remove inherited raid/heal/modern retaliation too.
        // The host's healRaidersGoal/attackPlayersGoal fields stay initialized by registerGoals;
        // aiStep:114-119 only mutates their inert cooldown/enable state after removal.
        targets.removeAllGoals(goal -> true);
        targets.addGoal(1, new com.mite.content.W07R196GoalSupport.Retaliate(self, false));
        targets.addGoal(2, new com.mite.content.W07R196GoalSupport.WitchNearestTarget(self));
		var selector = ((MobGoalSelectorAccessor) mob).mite$goalSelector();
		// AI-M13：canonical tv.java:36 `this.k().a(true)`（避水）+ tv.java:37-41 的 R196 goal 表，替换宿主
		// Witch.registerGoals 的 RangedAttackGoal/WaterAvoidingRandomStroll/LookAtPlayer/RandomLookAround 及 Raider 继承项
		// （R196 女巫无 raid goal）。pp 构造 k().e(true)（pp:7）。
		com.mite.content.MiteNavigatorFlags witchFlags = com.mite.content.MiteNavigatorFlags.of(self).install();
		witchFlags.setAvoidsWater(true);
		witchFlags.setCanEntitySwim(true);
		selector.removeAllGoals(goal -> true);
		selector.addGoal(1, new net.minecraft.world.entity.ai.goal.FloatGoal(self));                       // tv:37 pp
		selector.addGoal(2, new com.mite.content.MiteR196RangedAttackGoal<>(self, 1.0, 60, 10.0F));       // tv:38 qn(1.0,60,10)
		selector.addGoal(2, new com.mite.content.MiteR196WanderGoal(self, 1.0));                          // tv:39 qm
		selector.addGoal(3, new com.mite.content.W07R196GoalSupport.LookPlayer(self, 8.0F));              // tv:40 px
		selector.addGoal(3, new com.mite.content.MiteR196LookAroundGoal(self));                           // tv:41 ql
		selector.addGoal(3, new MiteR196WanderBackToSpawnGoal(mob, true));   // tv:44
		selector.addGoal(3, new MiteR196WitchRoamingGoal(mob));             // tv:45
	}
}
