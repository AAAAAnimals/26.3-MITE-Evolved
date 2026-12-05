package com.mite.mixin;

import com.mite.content.MiteNavigatorFlags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomStandGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * AI-P01..P10/P12/P14/P15/P17, AI-M08..M10：把被动生物宿主 registerGoals 残留的现代 goal 收敛回 R196 构造器 goal 表。
 * 只按「精确类」删除原版 goal（不误删 MITE 子类，如 MiteR196PlayerTargetGoal / PreyGoal / ocelot tempt 子类）。
 */
@Mixin(Mob.class)
public abstract class R196PassiveGoalTableMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
	private void mite$r196PassiveGoalTable(CallbackInfo ci) {
		Mob mob = (Mob) (Object) this;
		if (!(mob.level() instanceof ServerLevel) || !(mob instanceof PathfinderMob pm)) return;
		var key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
		if (key == null) return;
		GoalSelector goals = ((MobGoalSelectorAccessor) pm).mite$goalSelector();
		GoalSelector targets = ((MobGoalSelectorAccessor) pm).mite$targetSelector();
		switch (key.toString()) {
			case "minecraft:cow", "minecraft:mooshroom", "minecraft:pig", "minecraft:sheep" -> {
				// AI-P01/P02：rr:7-15 / ry:7-26 / rz:30-41 无 PanicGoal、无 WARS（漫游由 qm 承担）。
				mite$removeExact(goals, PanicGoal.class, WaterAvoidingRandomStrollGoal.class);
				// AI-P17：rr:7 / ry:7 / rz:30 this.k().a(true)
				MiteNavigatorFlags.of(mob).install().setAvoidsWater(true);
			}
			case "minecraft:chicken" -> {
				// AI-P01/P02：rq:13-20 无 PanicGoal/WARS；rq 不调用 k().a(true)，故不设避水。
				mite$removeExact(goals, PanicGoal.class, WaterAvoidingRandomStrollGoal.class);
				// AI-P15：rq:15 new qu(this, 1.0, yc.U.cv, false) —— 仅小麦种子（yc.java:40 U="seeds"）。
				mite$removeExact(goals, TemptGoal.class);
				goals.addGoal(3, new TemptGoal(pm, 1.0, s -> s.is(Items.WHEAT_SEEDS), false));
			}
			case "minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:skeleton_horse", "minecraft:zombie_horse" -> {
				// AI-P04/P05/P06: rs:45-55 has no WARS / RandomStand / Tempt.
				mite$removeExact(goals, WaterAvoidingRandomStrollGoal.class, RandomStandGoal.class,
						TemptGoal.class, LookAtPlayerGoal.class);
				// AI-P03: rs:48 this.c.a(3, new pr(this, 1.0))
				mite$removeExact(goals, FollowParentGoal.class);
				if (mob instanceof Animal animal) goals.addGoal(3, new FollowParentGoal(animal, 1.0));
				// px.java:9-62: watch current target first, then nearest player; 2%, 6 blocks, 40-79 ticks.
				goals.addGoal(7, new com.mite.content.MiteR196WatchClosestGoal(pm));
				// AI-P17: rs:44 this.k().a(true)
				MiteNavigatorFlags.of(mob).install().setAvoidsWater(true);
			}
			case "minecraft:wolf", "mite:dire_wolf" -> {
				// AI-P08 / AI-M08：sf:17-26 无躲羊驼 goal（Wolf.java:133 WolfAvoidEntityGoal）。
				goals.removeAllGoals(g -> g.getClass().getName().endsWith("Wolf$WolfAvoidEntityGoal"));
				// AI-P09 / AI-M10：sf:18-26 无 WARS（qm 承担漫游，见 MobCactusPanicMixin 7），其余宿主 goal 各上移 1 级：
				// sf:19 pw 3 / :20 qa 4 / :21 pq 5 / :22 pk 6 / :24 pi 8 / :25 px 9 / :26 ql 9。
				mite$removeExact(goals, WaterAvoidingRandomStrollGoal.class);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.LeapAtTargetGoal", 4, 3);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.MeleeAttackGoal", 5, 4);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.FollowOwnerGoal", 6, 5);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.BreedGoal", 7, 6);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.BegGoal", 9, 8);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.LookAtPlayerGoal", 10, 9);
				mite$reprioritize(goals, "net.minecraft.world.entity.ai.goal.RandomLookAroundGoal", 10, 9);
				// AI-P07 / AI-M09：sf:27-36 目标表无「愤怒玩家」/海龟/骷髅/ResetUniversalAnger（Wolf.java:145/147/148/149）。
				// 海龟目标（NonTameRandomTargetGoal 精确类）已由 R196WolfPreyMixin 移除。
				targets.removeAllGoals(g -> g.getClass() == NearestAttackableTargetGoal.class);
				mite$removeExact(targets, ResetUniversalAngerTargetGoal.class);
				// AI-P17：sf:16 this.k().a(true)
				MiteNavigatorFlags.of(mob).install().setAvoidsWater(true);
			}
			case "minecraft:ocelot" -> {
				// AI-P10：rx 构造器无现代 WARS（Ocelot.java:111）。
				mite$removeExact(goals, WaterAvoidingRandomStrollGoal.class);
				// AI-P12：rx 目标表无海龟（Ocelot.java:114）。
				targets.removeAllGoals(g -> g.getClass() == NearestAttackableTargetGoal.class
						&& ((NearestAttackableTargetGoalAccessor) g).mite$targetType()
						== net.minecraft.world.entity.animal.turtle.Turtle.class);
			}
			case "minecraft:iron_golem" -> {
				// AI-P14：sd:19-21 目标表 = qw 1 / qx 2 / qy(og, 0, false, true, th.a) 3；无愤怒玩家/ResetAnger。
				targets.removeAllGoals(g -> g.getClass() == NearestAttackableTargetGoal.class);
				mite$removeExact(targets, ResetUniversalAngerTargetGoal.class);
				// sd:21：间隔 0（不抽随机）、不需可见、nearbyOnly=true、筛选 th.a = instanceof th(IMob → Enemy)。
				targets.addGoal(3, new NearestAttackableTargetGoal<>(pm, Mob.class, 0, false, true,
						(LivingEntity t, ServerLevel l) -> t instanceof Enemy));
				// AI-P17：sd:10 this.k().a(true)
				MiteNavigatorFlags.of(mob).install().setAvoidsWater(true);
			}
			case "minecraft:snow_golem" -> MiteNavigatorFlags.of(mob).install().setAvoidsWater(true); // AI-P17：sb:5
			default -> { }
		}
	}

	@Unique
	@SafeVarargs
	private static void mite$removeExact(GoalSelector selector, Class<? extends Goal>... classes) {
		selector.removeAllGoals(g -> {
			for (Class<? extends Goal> c : classes) if (g.getClass() == c) return true;
			return false;
		});
	}

	@Unique
	private static void mite$reprioritize(GoalSelector selector, String className, int from, int to) {
		List<Goal> moved = new ArrayList<>();
		for (WrappedGoal w : selector.getAvailableGoals()) {
			if (w.getPriority() == from && w.getGoal().getClass().getName().equals(className)) moved.add(w.getGoal());
		}
		for (Goal g : moved) {
			selector.removeGoal(g);
			selector.addGoal(to, g);
		}
	}
}
