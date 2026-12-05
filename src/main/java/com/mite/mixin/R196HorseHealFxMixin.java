package com.mite.mixin;

import com.mite.content.MiteEntityFX;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code EnumEntityFX.heal} 的**马**消费点（`rs:753-760`）：
 * <pre>
 * if (temper_modifier > 0 && (horse_accepted_item || !this.bW()) && temper_modifier < this.cq()) {
 *    if (this.onServer()) this.entityFX(EnumEntityFX.heal);   // bcw:1832-1833 = spawnParticle(heart, 0.0F)
 *    horse_accepted_item = true;
 *    this.t(temper_modifier);                                  // 增 temper
 * }
 * </pre>
 *
 * <p><b>现代同构链（无需自造）</b>：{@code AbstractHorse} 的喂食门
 * （`AbstractHorse.java:483`：`temper > 0 &amp;&amp; (itemUsed || !isTamed()) &amp;&amp; getTemper() &lt; getMaxTemper()
 * &amp;&amp; !level().isClientSide()`）⇒ {@code modifyTemper(temper)}（`:250`，clamp 0..getMaxTemper）
 * ⇒ 与本 mixin 的落点**一一对应**（同一门、同一服务端限定）。
 *
 * <p>因此本 mixin 只做一件 R196 有、现代无的事：**在该处发 1 颗心形粒子**（`MiteEntityFX.heal`）。
 * **登记（位置约定）**：粒子随机位置沿用现代同方法内既有约定（`getRandomX(1.0)/getRandomY()+0.5/getRandomZ(1.0)`）。
 */
@Mixin(AbstractHorse.class)
public abstract class R196HorseHealFxMixin {
	@Inject(method = "modifyTemper", at = @At("TAIL"))
	private void mite$r196HealFxOnTemper(int amount, CallbackInfoReturnable<Integer> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;

		if (self.level() instanceof ServerLevel level) {   // canonical 同处 `if (this.onServer())`
			MiteEntityFX.heal(level, self);
		}
	}
}
