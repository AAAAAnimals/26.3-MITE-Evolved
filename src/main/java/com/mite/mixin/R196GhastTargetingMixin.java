package com.mite.mixin;

import java.util.Map;
import java.util.WeakHashMap;

import com.mite.content.MiteCubeAi;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ghast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AI-M17：恶魂索敌逐行对齐 canonical tj.java:83-92（bl() 每 tick）：
 * <pre>
 *   if (bq != null &amp;&amp; bq.M) bq = null;              // 死亡/移除即清空
 *   if (bq == null || br-- &lt;= 0) {
 *      bq = getClosestVulnerablePlayer(100.0);         // og.java:1531-1537：要求视线、排除创造/潜行×0.8/隐身折算
 *      if (bq != null) br = 20;
 *   }
 * </pre>
 * 选到 null 也写回（bq=null）；br 计数器只在选中时重置。
 * 注入 Mob#tick：26.3 Ghast 未覆写 tick。<b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196GhastTargetingMixin {
	private static final Map<Ghast, int[]> MITE$BR = new WeakHashMap<>();

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196GhastTargeting(CallbackInfo ci) {
		if (!((Object) this instanceof Ghast self) || !(self.level() instanceof ServerLevel)) {
			return;
		}
		int[] br = MITE$BR.computeIfAbsent(self, g -> new int[1]);
		LivingEntity target = self.getTarget();
		if (target != null && target.isRemoved()) { // tj.java:83-85
			target = null;
			self.setTarget(null);
		}
		if (target == null || br[0]-- <= 0) { // tj.java:87
			LivingEntity picked = MiteCubeAi.closestVulnerablePlayer(self, 100.0, true);
			self.setTarget(picked);
			if (picked != null) {
				br[0] = 20;
			}
		}
	}
}
