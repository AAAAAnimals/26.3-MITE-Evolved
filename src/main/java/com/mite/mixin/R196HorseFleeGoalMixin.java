package com.mite.mixin;

import com.mite.content.MiteLivestockFleeGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-299（FS-AI-HORSE-01）：马的逃跑从现代 {@code AbstractHorse.MountPanicGoal} 换成 R196 的
 * {@code EntityAIFleeAttackerOrPanic(this, 1.2F, 0.25F, true)}。
 *
 * <pre>
 * canonical rs:44-56（马的构造器）
 *   this.c.a(1, new EntityAIFleeAttackerOrPanic(this, 1.2F, 0.25F, true));
 *
 * modern AbstractHorse.addBehaviourGoals:148-152
 *   this.goalSelector.addGoal(1, new AbstractHorse.MountPanicGoal(1.2));   // ← 只有"逃跑"语义，缺逃逸方向搜索与 25% 恐慌
 * </pre>
 *
 * <p>差异（即本条目判定）：
 * <ol>
 *   <li>现代 {@code PanicGoal} 只在受伤时随机乱跑，**没有** {@code findPathAwayFromXYZ(attacker,16,48,true)} 的反向逃逸路径；</li>
 *   <li>没有 {@code chance_of_panicking = 0.25F} 的恐慌抽签、没有 {@code af()}（着火）触发、也没有
 *       {@code +0.2F} 恐慌加速与"卡住/无路径才重算"的刷新门。</li>
 * </ol>
 *
 * <p>做法：删掉所有 {@code PanicGoal} 实例（{@code MountPanicGoal extends PanicGoal}），
 * 在 priority 1 装 {@link MiteLivestockFleeGoal}（参数 1.2F / 0.25F / swim=true，逐字对应 {@code rs:52}）。
 * 现代 {@code TemptGoal}(3) 在 {@code R196PassiveGoalTableMixin} 中移除；canonical 的 FloatGoal 保留。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AbstractHorse.class)
public abstract class R196HorseFleeGoalMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$horseConstructorGoals(CallbackInfo ci) {
		// Undead horses do not call the host's addBehaviourGoals; rs has one shared constructor.
		mite$r196HorseFleeGoal(ci);
	}
	@Inject(method = "addBehaviourGoals", at = @At("TAIL"))
	private void mite$r196HorseFleeGoal(CallbackInfo ci) {
		PathfinderMob self = (PathfinderMob) (Object) this;
		GoalSelector goals = self.getGoalSelector();

		goals.removeAllGoals(goal -> goal instanceof PanicGoal); // 含 AbstractHorse.MountPanicGoal

		float[] params = {1.2F, 0.25F}; // canonical rs:52（全部马科共用同一个 R196 类 rs）
		MiteLivestockFleeGoal.install(self, 1);

		// FS-AI-HORSE-02：rs:53-55 的另外三条家畜类目标（优先级逐条照抄）。
		if(goals.getAvailableGoals().stream().noneMatch(w->w.getGoal() instanceof com.mite.content.MiteAvoidPotentialPredatorsGoal))
			goals.addGoal(2, new com.mite.content.MiteAvoidPotentialPredatorsGoal(self, 1.05F));
		if(goals.getAvailableGoals().stream().noneMatch(w->w.getGoal() instanceof com.mite.content.MiteSeekShelterFromRainGoal))
			goals.addGoal(4, new com.mite.content.MiteSeekShelterFromRainGoal(self));
		if(goals.getAvailableGoals().stream().noneMatch(w->w.getGoal() instanceof com.mite.content.MiteGetOutOfWaterGoal))
			goals.addGoal(4, new com.mite.content.MiteGetOutOfWaterGoal(self));
	}
}
