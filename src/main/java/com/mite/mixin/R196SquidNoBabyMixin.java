package com.mite.mixin;

import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 鱿鱼**没有幼体**（SF-0062，canonical `sc.java:1-289` 不继承 `nk`(AgeableMob)；`se.java:1`/`on.java:3` 层级里无
 * 年龄段，`of.java:253-255` 的幼体抑制与 `ze.java:43-74` 的刷怪蛋幼体门因此对鱿鱼恒不成立）。
 *
 * <p>现代 `Squid extends AgeableWaterCreature`（`Squid.java:38-105`）⇒ 自然生成可出幼体、成长/存档同步、
 * 刷怪蛋 `AgeableMob` 门产 −64000 年龄幼体，并额外触发掉落/经验/contained 抑制分支。
 * 本注入：`isBaby` 恒 false（渲染/尺寸/掉落按成体）、`setAge` 置空（不进入成长与幼体存档状态）。
 *
 * <p><b>为何挂在 {@code AgeableMob} 上</b>（2026-10-25 实测崩溃后修）：26.3 的 `isBaby()` / `setAge(int)`
 * 都**只在 {@code AgeableMob} 声明**（`AgeableMob.java:262` `public final boolean isBaby()`、
 * `:149 public void setAge(int)`），`Squid` 自身没有覆盖；而 Mixin 的注入点只在**目标类自身声明的方法**上解析
 * ⇒ 写成 `@Mixin(Squid.class)` + `method = "isBaby"` 会在启动期直接
 * `InvalidInjectionException: ... could not find any targets matching 'isBaby' in ... Squid`。
 * 因此改挂父类，并用 `instanceof Squid` 把效果限制在鱿鱼上（其它年龄段生物不受影响）。
 */
@Mixin(AgeableMob.class)
public class R196SquidNoBabyMixin {
	@Inject(method = "isBaby", at = @At("HEAD"), cancellable = true)
	private void mite$neverBaby(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Squid) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "setAge", at = @At("HEAD"), cancellable = true)
	private void mite$ignoreAge(int age, CallbackInfo ci) {
		if ((Object) this instanceof Squid) {
			ci.cancel();
		}
	}
}
