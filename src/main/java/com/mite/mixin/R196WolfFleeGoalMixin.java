package com.mite.mixin;

import com.mite.content.MiteLivestockFleeGoal;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 狼（{@code sf}）的逃跑/恐慌目标（F-0942）。
 *
 * <p>canonical {@code sf.java:37}：{@code this.c.a(1, new EntityAIFleeAttackerOrPanic(this, 1.0F, 0.0F, true));}
 * —— 优先级 1、移动速度 1.0F、{@code chance_of_panicking = 0.0F}（永不因随机抽签进入恐慌，只由
 * {@code af()}（着火）触发 {@code startPanicking()}）、{@code swimIfNecessary = true}。
 *
 * <p>现代 {@code Wolf.java:129-141} 在优先级 1 装的是
 * {@code TamableAnimal.TamableAnimalPanicGoal(1.5, DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES)}
 * （{@code extends PanicGoal}），其触发面、速度、以及「是否重算路径/是否 +0.2F 恐慌加速」都与 R196 不同，
 * 且狼族在 R196 没有任何 {@code PanicGoal} 实现。因此本 mixin 删除全部 {@code PanicGoal} 实例后，
 * 在优先级 1 安装 {@link MiteLivestockFleeGoal}（参数逐字对应 {@code sf:37}）。
 *
 * <p>狼实现 {@code MiteLivestock}（{@code LivestockMixin @Mixin(Animal.class)}），因此
 * {@code considerFleeing()}/{@code considerStopFleeing()} 走的是 canonical
 * {@code EntityLivestock:344-364} 的实现，不需要另建接口实现。
 *
 * <p><b>未游戏验证</b>（构建门禁见 FIX-LOG）。
 */
@Mixin(Wolf.class)
public abstract class R196WolfFleeGoalMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196WolfFleeGoal(CallbackInfo ci) {
		PathfinderMob self = (PathfinderMob) (Object) this;

		// canonical sf:19-38 的 goal 表里没有任何 PanicGoal（恐慌由 EntityAIFleeAttackerOrPanic 承担）。
		self.getGoalSelector().removeAllGoals(goal -> goal instanceof PanicGoal);

		// sf:37：参数 (movement_speed=1.0F, chance_of_panicking=0.0F, swim=true)
		self.getGoalSelector().addGoal(1, new MiteLivestockFleeGoal(self, 1.0F, 0.0F, true));
	}
}
