package com.mite.mixin;

import com.mite.content.W07R196GoalSupport;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * rg:1-38: standard and ignore-leaves caches share one owner and one tick boundary.
 * R196 每个 og（含全部敌对/中立生物）的 {@code l()} 都是 rg ⇒ 视线 = {@code nn.canEntityBeSeenFrom}
 * + {@code RaycastPolicies.for_vision}（玻璃/冰、传送门、栅栏、铁栏、液体透视；草/叶/藤/甘蔗 50% 阻碍）。
 * 2026-11-12 上机：原仅女巫/蝙蝠走此路径，其余生物用现代 COLLIDER 视线 ⇒ 隔玻璃墙的僵尸永不索敌 → 扩展到全部 Mob。
 */
@Mixin(Sensing.class)
public abstract class W07R196WitchSensingMixin {
	@Shadow @Final private Mob mob;

	@Inject(method = "hasLineOfSight", at = @At("HEAD"), cancellable = true)
	private void mite$sharedCanonicalSight(Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (mob.level().isClientSide()) return;
		// Direct MiteRaycast beneath canSee: it never calls Sensing.hasLineOfSight.
		// Do not insert alive/removed/part filters absent from rg.
		cir.setReturnValue(W07R196GoalSupport.canSee(mob, target, false));
	}
}
