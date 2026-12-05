package com.mite.mixin;

import com.mite.content.MiteSquidPredationGoal;

import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 鱿鱼 goal 表（SF-0057 用捕食 goal 复现 {@code sc.bl()}；SF-0065 再补齐 goal 集合差异）。
 *
 * <p>canonical {@code sc.java} **没有任何 Goal**：目标选择与随机游动都在 {@code bl():209-254} 里直接做
 * （{@code ab.nextInt(50)==0} 概率门 + 三分量精确等于 0 的判定），逃跑由基础 AI 承担。现代
 * {@code Squid.registerGoals():58-62} 注册了 {@code SquidRandomMovementGoal}(0) 与 {@code SquidFleeGoal}(1)，
 * 且随机游动 goal 的 {@code tick():313-321} 含 {@code noActionTime > 100 ⇒ movementVector = ZERO} 分支（R196 无），
 * 门用 {@code nextInt(reducedTickDelay(50))}（MITE 三 tick 节流下与 {@code nextInt(50)} 不同），并用
 * {@code hasMovementVector()} 的 1e-5 容差（canonical 是三分量精确 0）。
 *
 * <p>这里清空现代 goal 表，只挂回捕食 goal（其 {@code tick} 已按 {@code sc:211-250} 逐行复现概率门与零判定）。
 */
@Mixin(Squid.class)
public class R196SquidGoalsMixin {
	@Inject(method = "registerGoals", at = @At("HEAD"), cancellable = true)
	private void mite$clearModernGoals(CallbackInfo ci) {
		Squid squid = (Squid) (Object) this;
		((MobGoalSelectorAccessor) squid).mite$goalSelector().getAvailableGoals().clear();
		((MobGoalSelectorAccessor) squid).mite$goalSelector().addGoal(1, new MiteSquidPredationGoal(squid));
		ci.cancel(); // Do not let the host register RandomMovement/Flee after the clear.
	}
}
