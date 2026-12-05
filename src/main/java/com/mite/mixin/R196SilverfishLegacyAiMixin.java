package com.mite.mixin;

import com.mite.content.R196SilverfishLegacyAiBridge;

import com.mite.content.MiteSilverfish;
import com.mite.content.MiteSilverfishLegacyAiGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Silverfish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 普通蠹虫（canonical {@code tq}，非 {@link MiteSilverfish} 子类）旧 AI 链挂载点。
 *
 * <p><b>mixin 形态（P0 级修正）</b>：本类**不 extends、不声明构造器**，全部对自身实例的操作
 * 走 {@code (Mob)/(Silverfish)(Object) this} 强转。原因：
 * <ol>
 *   <li>旧实现没有 extends 却调用带参 super，并直接访问 Mob 方法，无法通过 Java 编译；
 *       现不声明构造器，通过显式自身强转访问宿主。双 mixin 构造器合并冲突的旧推测未经证实，
 *       不作为本修复的依据。</li>
 *   <li>{@code @Shadow} 只解析**目标类自身**声明的成员（本仓 {@code handlePortal} P0 教训）：
 *       {@code getGoalSelector()} 声明在 {@code Mob:1420}、{@code targetSelector} 声明在 {@code Mob:136}，
 *       都不是 {@code Silverfish} 自身成员 ⇒ 不用 {@code @Shadow}，改用
 *       {@code (Mob)(Object)this} 直调 public getter 与既有 accessor
 *       {@link R196MobTargetSelectorAccessor#mite$targetSelector()}。</li>
 * </ol>
 *
 * <p>职责（全部为「新增」，不动 {@link R196SilverfishAttributesMixin} 已有改动；同类双 mixin 共存）：
 * <ol>
 *   <li>{@code registerGoals} RETURN：摘除现代目标选择器与 {@code MeleeAttackGoal}，再追加
 *       {@link MiteSilverfishLegacyAiGoal}（priority 0，MOVE/LOOK 独占）；</li>
 *   <li>{@code aC} 攻击冷却承载：canonical {@code aC} 是 EntityLivingBase 字段，tq 的
 *       {@code a(nn,float):75} 使用；普通蠹虫无 {@code MiteSilverfish} 基类 ⇒ 本 mixin
 *       @Unique 承载，在 {@code Silverfish.tick()}（自身声明，:94）HEAD 每 tick 递减 ——
 *       对应 canonical {@code of.l_():210-213}（AI 之前递减）；</li>
 *   <li>{@code on.bl:146 last_tick_harmed_by_cactus}：@Unique long，{@code hurtServer} 且
 *       source 为仙人掌时打 {@code gameTime}；</li>
 *   <li>canonical {@code tq.bl:159-165} 收尾的**调用点**：本 mixin 持有 goal 引用，由
 *       {@link R196SilverfishAttributesMixin} 的 {@code customServerAiStep} 在「递减 + 扫描」之后
 *       经 {@link R196SilverfishLegacyAiBridge#mite$runLegacyAiTail()} 触发（保 canonical 同 tick 次序）。</li>
 * </ol>
 *
 * <p>攻击唯一由旧 AI 的 {@code on.bl:121 -> tq.a:73-78} 触发。未经 canonical 证实的
 * {@code push(Entity)} 攻击扩展已移除，避免未锁定目标时提前攻击或碰撞更换被攻击实体。
 */
@Mixin(Silverfish.class)
public abstract class R196SilverfishLegacyAiMixin implements R196SilverfishLegacyAiBridge {
	@Unique
	private int mite$legacyAttackCooldown;

	/** canonical {@code on.last_tick_harmed_by_cactus}（初值 0 ⇒ &lt;1 ⇒ 视为 -1，不可触发）。 */
	@Unique
	private long mite$lastCactusHarmTick;

	/**
	 * 本 mixin 在 {@code registerGoals} 追加的旧 AI goal，用于把 canonical {@code tq.bl:159-165}
	 * 收尾延后到「递减 + infested-stone 扫描」之后执行（见 {@link #mite$runLegacyAiTail()}）。
	 */
	@Unique
	private MiteSilverfishLegacyAiGoal mite$legacyGoal;

	// ---------------------------------------------------------------------------------------------
	// 1. 挂载旧 AI goal（tq.e_():23-25 = false ⇒ 旧链而非新 AI）
	// ---------------------------------------------------------------------------------------------

	@Inject(method = "registerGoals", at = @At("RETURN"))
	private void mite$addLegacyAi(CallbackInfo ci) {
		// AI-A20：自定义蠹虫同走旧链（tq 子类不覆写 e_/bl/a(nn,float)），不再跳过。
		Mob self = (Mob) (Object) this;
		// F4：canonical 的目标唯一来源是 on.bl 的 on.j（经 bN()/setEntityToAttack 同步）；
		// 26.3 的 HurtByTargetGoal/NearestAttackableTargetGoal（Silverfish:48-49）会独立写
		// mob.getTarget()，与本 goal 的 target 字段形成双源 ⇒ 全部摘除。
		((R196MobTargetSelectorAccessor) (Object) this).mite$targetSelector().removeAllGoals(goal -> true);
		// 26.3 MeleeAttackGoal（Silverfish:46）与本 goal 抢 MOVE/LOOK，且会绕过 tq.a 的 1.2F 距离/
		// 垂直重叠/20tick 冷却自行 doHurtTarget ⇒ 摘除（canonical 攻击只经 tq.a:73-78）。
		self.getGoalSelector().removeAllGoals(goal -> goal instanceof MeleeAttackGoal);
		// AI-A19：tq 旧链（of.java:2077-2087 bf()=false ⇒ bl()）不跑任何新 AI task；Silverfish:44-45 的
		// FloatGoal/ClimbOnTopOfPowderSnowGoal 残留会抢先跳跃/漂浮（canonical 只有 on.bl:232 nextFloat<0.8 液体跳）⇒ 全部摘除。
		self.getGoalSelector().removeAllGoals(goal -> true);
		// canonical 旧链无 priority 概念；0 让本 goal 先于 FloatGoal/ClimbOnTopOfPowderSnow 决策。
		MiteSilverfishLegacyAiGoal legacyGoal = new MiteSilverfishLegacyAiGoal((Silverfish) (Object) this);
		self.getGoalSelector().addGoal(0, legacyGoal);
		// 收尾（tq.bl:159-165）必须在「递减 + 扫描」之后，故本处只保存引用，由 Attributes 侧调用。
		this.mite$legacyGoal = legacyGoal;
	}

	// ---------------------------------------------------------------------------------------------
	// 2. aC 冷却递减（canonical of.l_():210-213，AI 之前；现代等价 = Silverfish.tick() HEAD）
	// ---------------------------------------------------------------------------------------------

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$tickLegacyCooldown(CallbackInfo ci) {
		// AI-A20：自定义蠹虫同走旧链（tq 子类不覆写 e_/bl/a(nn,float)），不再跳过。
		// of:210-213：if (aC > 0) --aC（每 tick 一次，服务端；本 goal 只在服务端跑）。
		if (this.mite$legacyAttackCooldown > 0) {
			this.mite$legacyAttackCooldown--;
		}
	}

	// ---------------------------------------------------------------------------------------------
	// 3. 仙人掌打点（on.bl:146 last_tick_harmed_by_cactus）
	// ---------------------------------------------------------------------------------------------

	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$noteCactusHarm(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		// AI-A20：自定义蠹虫同走旧链（tq 子类不覆写 e_/bl/a(nn,float)），不再跳过。
		// canonical 打点条件：伤害来自仙人掌 ⇒ 记录 level 时间。modern 等价判定：
		// source.is(DamageTypes.CACTUS)（仙人掌直接伤害；间接坠落其上仍是 cactus source）。
		if (cir.getReturnValueZ()
				&& source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)) {
			this.mite$lastCactusHarmTick = level.getGameTime();
		}
	}

	// ---------------------------------------------------------------------------------------------
	// duck 实现（R196SilverfishLegacyAiBridge）
	// ---------------------------------------------------------------------------------------------

	@Override
	public int mite$getLegacyAttackCooldown() {
		return this.mite$legacyAttackCooldown;
	}

	@Override
	public void mite$setLegacyAttackCooldown(int value) {
		this.mite$legacyAttackCooldown = value;
	}

	@Override
	public long mite$getLastCactusHarmTick() {
		return this.mite$lastCactusHarmTick;
	}

	/**
	 * canonical {@code tq.bl:159-165}：由 {@code R196SilverfishAttributesMixin#customServerAiStep}
	 * 在「递减 + 扫描」之后调用一次（次序见 {@link R196SilverfishLegacyAiBridge#mite$runLegacyAiTail()}）。
	 */
	@Override
	public void mite$runLegacyAiTail() {
		MiteSilverfishLegacyAiGoal goal = this.mite$legacyGoal;
		if (goal != null) {
			goal.runTickTail();
		}
	}
}
