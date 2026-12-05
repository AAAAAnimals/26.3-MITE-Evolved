package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问 {@code Mob.targetSelector}（26.3 {@code Mob} 的 {@code protected final GoalSelector targetSelector}）。
 *
 * <p>用途（R196 女巫狼批次）：{@code R196WolfHostilityMixin} 需在 {@code Wolf.registerGoals} 里注册 R196
 * {@code sf:36} 的 {@code EntityAITargetIfHostileToPlayers} 等价目标（{@code NearestAttackableTargetGoal}），
 * 但目标 AI 选择器字段声明在 **超类 `Mob`**（mixin 类非子类，`protected` 不可直接访问；`@Shadow` 只解析**目标类自身**成员
 * ——见本仓 `handlePortal` P0 教训）⇒ 以 accessor 接口注入（与 {@link ItemEntityPickupDelayAccessor} 同法）。
 */
@Mixin(Mob.class)
public interface R196MobTargetSelectorAccessor {
	@Accessor("targetSelector")
	GoalSelector mite$targetSelector();
}
