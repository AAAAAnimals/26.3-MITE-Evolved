package com.mite.mixin;

import com.mite.content.MiteAiWorld;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-283 第 1 块：**生物侧触及**（canonical {@code og:1629-1664}）。只改"够不够得到"，
 * **不碰**伤害数值 / 附魔 / 药水（那属 `O-239`）。
 *
 * <p>现代 {@code Mob.isWithinMeleeAttackRange(LivingEntity)} 是所有近战 goal 的唯一射程判定入口；
 * 本 mixin 在 HEAD 直接给出 R196 的结果：
 * <pre>
 * og:1644-1660  isTargetWithinStrikingDistance
 *   rp(≈Animal) ⇒ distSq(pos, target.x, bbox.minY, target.z) &lt;= (O*1.75F)² + target.O + bonus
 *   否则        ⇒ sqrt(distSq) &lt;= 1.5F + bonus*0.6F
 * og:1629-1642  hasLineOfStrike：攻击点(1) × 目标点(3 = 0.50/0.90/0.10)，任一物理触及射线无遮挡
 * </pre>
 *
 * <p><b>可观察结论</b>：① 隔一堵墙打不到（三条射线全被挡）；② 生物够得着的边界不再是现代常数，
 * 而是 {@code (宽×1.75)² + 目标宽 + 手持 reachBonus}（rp 支）或 {@code 1.5 + bonus×0.6}（其它支）。
 *
 * <p>**未游戏验证**。
 */
@Mixin(Mob.class)
public class R196MobMeleeReachMixin {
	@Inject(method = "isWithinMeleeAttackRange", at = @At("HEAD"), cancellable = true)
	private void mite$r196MeleeReach(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		Mob self = (Mob) (Object) this;
		cir.setReturnValue(MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(self, target));
	}
}
