package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;
import net.minecraft.world.entity.monster.spider.Spider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MOB-AUDIT（2026-10-29，spider 链 P0-4）：蛛形纲不要求「看得见目标」。
 *
 * <pre>
 * canonical EntityArachnid.java:252-255
 *   public boolean requiresLineOfSightToTargets() { return false; }
 * </pre>
 *
 * <p>26.3 里该语义只体现在 {@code TargetGoal} 的 {@code mustSee} 上，而所有默认目标
 * （{@code NearestAttackableTargetGoal} 等）都按 {@code mustSee=true} 构造。
 * 这里把 {@code TargetGoal} 内部所有 {@code getSensing().hasLineOfSight(target)} 调用
 * 对蛛形纲短路为 {@code true}，其余门（团队/距离/可达/创造模式）全部保留。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(net.minecraft.world.entity.ai.goal.target.TargetGoal.class)
public abstract class R196ArachnidNoLineOfSightMixin {
	@Shadow
	protected Mob mob;

	@Redirect(method = "canContinueToUse", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/sensing/Sensing;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean mite$r196ArachnidNoLineOfSight(Sensing sensing, Entity observed) {
		if (this.mob instanceof Spider) {
			return true; // canonical requiresLineOfSightToTargets() == false
		}

		return sensing.hasLineOfSight(observed);
	}
}
