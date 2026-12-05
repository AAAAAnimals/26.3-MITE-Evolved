package com.mite.mixin;

import com.mite.content.MiteAvoidFireGoal;
import com.mite.content.MiteMoveToFoodItemGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.cow.AbstractCow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237 第三步：R196 {@code rr}（牛）经 {@code EntityLivestock → rp:8} 装配
 * {@code this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));}。
 *
 * <p><b>为什么是 {@code AbstractCow}</b>：`Cow` 自身不声明 `registerGoals()`（在 `AbstractCow` 上），
 * Mixin 不能注入继承来的方法。R196 的 {@code rw}（蘑菇牛）`extends rr` ⇒ **同样继承该 goal**，
 * 而现代 `MushroomCow` 也 `extends AbstractCow` ⇒ 两者覆盖集合**恰好相同**（Cow + MushroomCow）。
 * **未游戏验证**。
 */
@Mixin(AbstractCow.class)
public class R196CowAvoidFireMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$avoidFire(CallbackInfo ci) {
		MiteMoveToFoodItemGoal.install((PathfinderMob) (Object) this, 1); // canonical rp:7
		MiteAvoidFireGoal.install((PathfinderMob) (Object) this);           // canonical rp:8
	}
}
