package com.mite.mixin;

import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import com.mite.content.MiteFrenzy;
import com.mite.content.MiteGelatinousCube;
import com.mite.content.MiteHellhound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 铁傀儡近战与目标选择按 R196 {@code sd} 构造器表（{@code sd.java:11-21}）。
 *
 * <pre>
 * sd:11  this.c.a(1, new qa(this, 1.0, true));                       // EntityAIAttackOnCollide, longMemory
 * sd:19  this.d.a(1, new qw(this));                                 // 村庄防御（R196IronGolemVillageMixin 注册）
 * sd:20  this.d.a(2, new qx(this, false));                          // 受击反击，不呼叫同伴
 * sd:21  this.d.a(3, new qy(this, og.class, 0, false, true, th.a)); // EntityLiving (og) with IMob (th), no chance roll or sight check, nearbyOnly
 * </pre>
 *
 * <p>宿主 {@code IronGolem.registerGoals:68-83} 另有 {@code HurtByTargetGoal}、玩家怒气
 * {@code NearestAttackableTargetGoal(Player,10,…,isAngryAt)}、{@code Mob/Enemy} 每 5 刻抽签目标及
 * {@code ResetUniversalAngerTargetGoal}；R196 均无 ⇒ 仅移除这几类宿主 goal（按精确类匹配，不碰端口自己的子类），
 * 替换为 {@link com.mite.content.W07R196GoalSupport.Retaliate}（qx）与
 * {@link com.mite.content.MiteNearestAttackableTargetGoal}（qy）。宿主 {@code MeleeAttackGoal} 换成完整 qa 端口
 * {@link com.mite.content.MiteMeleeAttackGoal}（targetClass=null，qa 的 3 参构造）。
 *
 * <p>旧实现在 {@code Mob.tick} 每 10 刻把 32 格盒内最近的 {@code Enemy} 直接设为目标：既无 nearbyOnly 寻路可达判定，
 * 也与仍保留的宿主目标 goal 叠加抽随机数，已撤销。仅作用于原版铁傀儡（土/火元素、黏土傀儡自带 goal 表）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(IronGolem.class)
public abstract class R196IronGolemTargetMixin extends AbstractGolem {
	protected R196IronGolemTargetMixin(EntityType<? extends AbstractGolem> type, Level level) {
		super(type, level);
	}

	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196GolemGoalTables(CallbackInfo ci) {
		IronGolem self = (IronGolem) (Object) this;
		if (!(self.getType() == EntityTypes.IRON_GOLEM)) return;
		var goals = ((MobGoalSelectorAccessor) self).mite$goalSelector();
		goals.removeAllGoals(goal -> goal.getClass() == MeleeAttackGoal.class);
		goals.addGoal(1, new com.mite.content.MiteMeleeAttackGoal(self, null, 1.0, true)); // sd:11

		var targets = ((MobGoalSelectorAccessor) self).mite$targetSelector();
		targets.removeAllGoals(goal -> goal.getClass() == HurtByTargetGoal.class
				|| goal.getClass() == NearestAttackableTargetGoal.class
				|| goal.getClass() == ResetUniversalAngerTargetGoal.class);
		targets.addGoal(2, new com.mite.content.W07R196GoalSupport.Retaliate(self, false)); // sd:20
		targets.addGoal(3, new com.mite.content.MiteNearestAttackableTargetGoal<>(self, Mob.class, 0, false, true,
				(target, level) -> target instanceof Mob mob && mite$isR196Hostile(mob))); // sd:21
	}

	@org.spongepowered.asm.mixin.Unique
	private static boolean mite$isR196Hostile(Mob mob) {
		// ti:3-5 / nt:176-233: tm (including the non-frenzied tg), tj, sk, EntityCubic, EntityHellhound.
		return MiteFrenzy.hasR196BloodMoonFrenzy(mob) || (mob.getType() == EntityTypes.ENDERMAN)
				|| (mob.getType() == EntityTypes.GHAST) || (mob.getType() == EntityTypes.ENDER_DRAGON)
				|| (mob.getType() == EntityTypes.SLIME) || (mob.getType() == EntityTypes.MAGMA_CUBE)
				|| mob instanceof MiteGelatinousCube || mob instanceof MiteHellhound;
	}

	@Inject(method = "doPush", at = @At("HEAD"), cancellable = true)
	private void mite$r196CollisionTarget(Entity entity, CallbackInfo ci) {
		if (!(this.getType() == EntityTypes.IRON_GOLEM)) return;
		if (entity instanceof Mob mob && mite$isR196Hostile(mob) && this.getRandom().nextInt(20) == 0) {
			this.setTarget(mob); // sd:64-69
		}
		super.doPush(entity);
		ci.cancel();
	}

	@Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
	private void mite$r196AllowsCreepers(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		if ((this.getType() == EntityTypes.IRON_GOLEM) && (target.getType() == EntityTypes.CREEPER)) {
			cir.setReturnValue(super.canAttack(target)); // sd:105-108 excludes players only for player-created golems.
		}
	}

	@Redirect(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/golem/IronGolem;updatePersistentAnger(Lnet/minecraft/server/level/ServerLevel;Z)V"))
	private void mite$skipHostAnger(IronGolem golem, ServerLevel level, boolean stayAngryIfTargetPresent) {
		if (!(golem.getType() == EntityTypes.IRON_GOLEM)) golem.updatePersistentAnger(level, stayAngryIfTargetPresent);
	}
}