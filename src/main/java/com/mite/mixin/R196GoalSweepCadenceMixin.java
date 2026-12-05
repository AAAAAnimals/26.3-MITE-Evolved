package com.mite.mixin;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F-0021：canonical {@code pt}（= {@code EntityAITasks}）的**唯一** 3 tick 扫描节拍。
 *
 * <pre>
 * pt:9   private int d;                     // 每实例计数器（goalSelector / targetSelector 各自一份）
 * pt:10  private int e = 3;                 // 硬编码 3，全类无 setter
 * pt:57  if (this.d++ % this.e == 0) { ...shouldExecute 扫描/启动（含互斥 flag 与优先级）... }
 *        else { ...只对 running 做 canContinue（b()）检查，不通过就 stop... }
 * pt:97-99 for (运行中的任务) task.e();     // 逐刻 tick 仍然每 tick
 * </pre>
 *
 * <p><b>本 mixin 是唯一节流入口。</b>历史实现有 {@code R196GoalCadenceMixin} 与
 * {@code R196GoalSweepCadenceMixin} 两个 {@code @Inject(HEAD, cancellable)} 同时挂
 * {@code GoalSelector.tick}，两者各推一个计数器 ⇒ 目标实际以约 9 tick 为周期选择（双倍节流），
 * 与 canonical 的 3 tick 不符。现已合并为本文件：单计数器、扫描刻走 vanilla 原路径、
 * 非扫描刻只做「运行中目标的 flag/continue 检查 + 锁定清理 + 逐刻 tick」。
 *
 * <p>语义对照：
 * <ul>
 *   <li>扫描刻（{@code d % 3 == 0}）：完全交回 vanilla {@code GoalSelector.tick}，由其完成
 *       goalCleanup（停掉 flag 被禁或 canContinue 失败者）、按优先级启动新目标并锁定 flag，
 *       最后 {@code tickRunningGoals(false)} —— 与 {@code pt:57-95} 的扫描分支 + {@code :97-99} 对齐。</li>
 *   <li>非扫描刻：只遍历运行中目标，{@code disabledFlags} 相交或 {@code !canContinueToUse()} ⇒ stop；
 *       清理已停止目标的 flag 锁；仍然 {@code tickRunningGoals(true)}（canonical 的 {@code task.e()} 每 tick 都跑）。</li>
 * </ul>
 *
 * <p><b>未游戏验证</b>（NOT_TESTED）：指南要求用可记录事件的假目标在 ≥12 刻内核对扫描刻 0/3/6/9 与逐刻 tick。
 */
@Mixin(GoalSelector.class)
public abstract class R196GoalSweepCadenceMixin {
	@Shadow
	@Final
	private Map<Goal.Flag, WrappedGoal> lockedFlags;

	@Shadow
	@Final
	private Set<WrappedGoal> availableGoals;

	@Shadow
	@Final
	private EnumSet<Goal.Flag> disabledFlags;

	@Shadow
	public abstract void tickRunningGoals(boolean forceTickAllRunningGoals);

	/** canonical {@code pt.d}：每实例计价，**不得**写成 static。 */
	@Unique
	private int mite$goalCadenceCounter;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196ThreeTickCadence(CallbackInfo ci) {
		// pt:57 —— 每 3 次调用做一次完整扫描；扫描刻交回 vanilla
		if (this.mite$goalCadenceCounter++ % 3 == 0) {
			return;
		}

		// pt:57 else 分支：只对运行中的任务做 continue 检查（含 flag 门）
		for (WrappedGoal wrapped : this.availableGoals) {
			if (wrapped.isRunning()
					&& (!wrapped.canContinueToUse() || anyFlagDisabled(wrapped, this.disabledFlags))) {
				wrapped.stop();
			}
		}

		// vanilla tick 会清理已停止目标的 flag 锁；非扫描刻必须自行复刻，避免陈旧锁阻塞扫描刻启动
		this.lockedFlags.entrySet().removeIf(entry -> !entry.getValue().isRunning());

		// pt:97-99 —— 运行中任务的 tick 仍然每 tick
		this.tickRunningGoals(true);

		ci.cancel();
	}

	@Unique
	private static boolean anyFlagDisabled(WrappedGoal goal, EnumSet<Goal.Flag> disabled) {
		for (Goal.Flag flag : goal.getGoal().getFlags()) {
			if (disabled.contains(flag)) {
				return true;
			}
		}
		return false;
	}
}
