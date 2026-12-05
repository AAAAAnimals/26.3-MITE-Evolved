package com.mite.mixin;

import com.mite.content.MiteDamageSources;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.animal.AgeableWaterCreature;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 鱿鱼出水窒息 = {@code nb.reverse_drown}（工单 09）。
 *
 * <p>canonical {@code se.java:23-43 y()}（`se` =鱿鱼基类，唯一子类 `sc extends se`；`sc` 0.95×0.95 / 最大生命 10 / 音效 null
 * ⇒ R196 `EntitySquid`）：
 * <pre>
 * if (this.T() &amp;&amp; !this.H()) {            // 未在水里
 *    this.g(--var1);                        // 空气 −1
 *    if (this.al() == -20) { this.g(0); if (onServer()) attackEntityFrom(new Damage(nb.reverse_drown, 2.0F)); }
 * } else { this.g(300); }
 * </pre>
 *
 * <p>现代同构点 = `AgeableWaterCreature.handleAirSupply(int):37-47`（`isAlive() &amp;&amp; !isInWater()` ⇒ 空气 −1，
 * 溺水阈值 ⇒ `setAirSupply(0)` + **2.0F**；否则空气 300）—— **数值完全一致**，唯一差异是伤害**类型**：
 * 现代 `this.damageSources().drown()`（= {@code DROWN}，即 R196 的 {@code nb.e}「溺水」）⇒ 本注入换成
 * {@code mite:reverse_drown}（R196 **不同实例**；{@code nb.isDrowning()} 只认 {@code nb.e} ⇒ 溺水的免疫链不应作用于它）。
 *
 * <p><b>注入点（`javap` 实证）</b>：`AgeableWaterCreature.handleAirSupply` 偏移 42
 * `invokevirtual #61 // Method hurt:(Lnet/minecraft/world/damagesource/DamageSource;F)V` —— **owner 省略 ⇒ 接收者 = 宿主类**
 * （⇒ `target` 写 `Lnet/minecraft/world/entity/animal/AgeableWaterCreature;hurt(...)V`，处理器首参 = `AgeableWaterCreature`；
 * 与 `R196ArrowWanderMixin` 同款约定）。{@code hurt} 为 `Entity.hurt`（`public final void`）。
 *
 * <p><b>登记（范围）</b>：只接**鱿鱼链**（`AgeableWaterCreature`，= canonical `se`）；现代**鱼**（`AbstractFish extends WaterAnimal`）
 * 在 R196 **不存在** ⇒ 其 `handleAirSupply`（`WaterAnimal:37-47`，同样 2.0F）**保持现代 `DROWN` 不动**（不擅自扩到非 R196 内容）。
 */
@Mixin(AgeableWaterCreature.class)
public class R196ReverseDrownMixin {
	@Redirect(method = "handleAirSupply", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/AgeableWaterCreature;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void mite$r196ReverseDrown(AgeableWaterCreature self, DamageSource source, float damage) {
		self.hurt(MiteDamageSources.reverseDrown(self.level()), damage);   // canonical nb.reverse_drown（2.0F 由调用方传入）
	}
}
