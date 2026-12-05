package com.mite.mixin;

import com.mite.content.MiteGhoul;
import com.mite.content.MiteMeleeAttackGoal;
import com.mite.content.MiteMoveToFoodItemGoal;
import com.mite.content.MiteMoveToTreeGoal;
import com.mite.content.MiteR196LookAroundGoal;
import com.mite.content.MiteR196WanderGoal;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 tw:13-32 goal registration order. qd = restriction/home, qc = village doors.
 * Wight and Ghoul define their own non-tw tables. Home/LookPlayer/Retaliate use qd/px/qx ports;
 * qc village doors remain a separate documented source residual; pj (pm+pj) is now ported by
 * com.mite.content.MiteBreakWoodenDoorGoal at goal 1 (canonical tw:16-24, same as EntityGhoul).
 * Canonical melee/nearest target helpers are owned by W09/W01 respectively.
 * No runtime or compile validation has been executed for this batch.
 */
@Mixin(Zombie.class)
public abstract class R196ZombieGoalsMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196ZombieGoals(CallbackInfo ci) {
		if ((Object) this instanceof MiteGhoul || (Object) this instanceof com.mite.content.MiteWight) {
			return; // EntityGhoul/EntityWight each owns its independent non-tw table.
		}

		Mob self = (Mob) (Object) this;
		net.minecraft.world.entity.PathfinderMob pathfinder = (net.minecraft.world.entity.PathfinderMob) (Object) this;
		net.minecraft.world.entity.ai.goal.GoalSelector goals =
				((com.mite.mixin.MobGoalSelectorAccessor) (Object) this).mite$goalSelector();
		net.minecraft.world.entity.ai.goal.GoalSelector targets =
				((com.mite.mixin.MobGoalSelectorAccessor) (Object) this).mite$targetSelector();

		goals.removeAllGoals(goal -> true);
		targets.removeAllGoals(goal -> true);

		// tn.bf():24-26 = false ⇒ 僵尸猪人走旧 AI（on.bl），不跑 tw 的 goal 表。
		// 索敌/碰撞攻击/重路/游走由 MiteZombifiedPiglinLegacyAiGoal 承载；移速走 MiteLegacyPathMovement。
		if ((Object) this instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin piglin) {
			goals.addGoal(0, new com.mite.content.MiteZombifiedPiglinLegacyAiGoal(piglin));
			return;
		}

		// ---- goalSelector：tw:16-24,28 ----
		// AI-U11：EntityAnimalWatcher.java:12 super ctor 先登记 c.a(1, EntityAIWatchAnimal)（在 tw:16 之前）。
		goals.addGoal(1, new com.mite.content.MiteWatchAnimalGoal(self, ((com.mite.content.MiteDigger) self).mite$watcher()));
		goals.addGoal(0, new FloatGoal(self));                                      // pp
		goals.addGoal(1, new com.mite.content.MiteBreakWoodenDoorGoal(self)); // pj（pm+pj 全时序）
		goals.addGoal(2, new MiteMeleeAttackGoal(self, Player.class, 1.0, false));  // qa(uf,1.0,false)
		goals.addGoal(3, new MiteMeleeAttackGoal(self, Villager.class, 1.0, true)); // qa(ub,1.0,true)
		goals.addGoal(4, new MiteMeleeAttackGoal(self, Animal.class, 1.0, true)); // tw:29 qa(rp,1.0,true)
		goals.addGoal(4, new com.mite.content.W07R196GoalSupport.Home(pathfinder, 1.0)); // qd
		// AI-U09（2026-11-11）：tw.java:21 qc(this,1.0,false) —— qc.java:1-107 逐行移植，村庄/门走 MiteVillageManager/ri 载体。
		goals.addGoal(5, new com.mite.content.MiteR196MoveThroughVillageGoal(pathfinder, 1.0, false));
		// AI-U10：tw.java:80-83 setVillager 的 qp(1)/po(2) 分支以 wasVillagerThatWasGeneratedWithVillage() 为门，
		// 而 tw.java:325-327 恒 false 且全源无覆写 ⇒ R196 中该分支不可达，端口不登记任何 goal（与 R196 等价）。
		goals.addGoal(6, new MiteR196WanderGoal(pathfinder, 1.0));                  // qm
		goals.addGoal(7, new com.mite.content.W07R196GoalSupport.LookPlayer(pathfinder, 8.0F)); // px
		goals.addGoal(7, new MiteR196LookAroundGoal(self));                         // ql
		goals.addGoal(2, new MiteMoveToFoodItemGoal(pathfinder, 1.0F, true));       // tw:28
		// F-0354：tw:31 `this.c.a(3, new EntityAIMoveToTree(this, 1.0F))` —— 优先级 3，与 tw:19 的
		// qa(ub,1.0,true) 同档（GoalSelector 同档轮转）；goal 本体由 W04 的 MiteMoveToTreeGoal 承担。
		goals.addGoal(3, new MiteMoveToTreeGoal(pathfinder, 1.0F));

		// ---- targetSelector：tw:25-27,30 ----
		targets.addGoal(1, new com.mite.content.W07R196GoalSupport.Retaliate(pathfinder, true)); // qx(this,true)

		targets.addGoal(2, new com.mite.content.MiteNearestAttackableTargetGoal<>(pathfinder, Player.class, 0, true, false, null));    // qy(uf,0,true)
		targets.addGoal(2, new com.mite.content.MiteNearestAttackableTargetGoal<>(pathfinder, Villager.class, 0, false, false, null)); // qy(ub,0,false)
		targets.addGoal(3, new com.mite.content.MiteNearestAttackableTargetGoal<>(pathfinder, Animal.class, 10, true, false, null));    // qy(rp,10,true)
	}
}
