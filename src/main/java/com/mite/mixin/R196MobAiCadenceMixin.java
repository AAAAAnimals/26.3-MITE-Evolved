package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * O-291（FS-AI-01）：把"实体 tick 节拍"还原成 R196 的**每 tick 一次**。
 *
 * <p>canonical {@code pt}（= {@code EntityAITasks}）的节拍以**实体 tick 计数**为基准：
 * <pre>
 * pt:9-10  private int d; private int e = 3;
 * pt:57    if (this.d++ % this.e == 0) { ...shouldExecute 扫描... }
 *          else { ...只对 running 做 canContinue... }
 * pt:97-99 for (running) task.e();       // tick() 每 tick
 * og:768-777  每 tick：checkDespawn → targetSelector.a() → goalSelector.a() → navigation...
 * </pre>
 *
 * <p>现代 {@code Mob.serverAiStep:717-732} 用 {@code (tickCount + getId()) % 2} 做了**隔 tick 优化**：
 * 奇数 tick 只调 {@code tickRunningGoals(false)}，不调 {@code GoalSelector.tick()}。
 * 于是"每 3 实体 tick 扫描一次"（{@link R196GoalSweepCadenceMixin}）被叠加成**每 6 tick 一次**，
 * 所有在 {@code canUse()} 里抽随机的 goal 触发率只有 R196 的一半。
 *
 * <p>本 mixin 把隔 tick 分支里的 {@code tickRunningGoals(boolean)} 调用改写成完整的 {@code tick()}，
 * 使选择器**每实体 tick** 都被调用一次 ⇒ 叠加 3-tick 扫描节拍后正好等于 canonical 的 3 tick。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196MobAiCadenceMixin {
	@Redirect(method = "serverAiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
	private void mite$r196FullTickEveryEntityTick(GoalSelector selector, boolean forceTickAllRunningGoals) {
		// canonical og:774/777 —— 两个选择器每 tick 都完整跑一遍（扫描节拍由 GoalSelector 层的 %3 负责）
		selector.tick();
	}
}
