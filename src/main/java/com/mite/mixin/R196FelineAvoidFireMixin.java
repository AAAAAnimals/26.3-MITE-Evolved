package com.mite.mixin;

import com.mite.content.MiteAvoidFireGoal;
import com.mite.content.MiteMoveToFoodItemGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237 第三步：R196 {@code rx}（猫 / 豹猫一支）经 `oq → rp:8` 装配
 * {@code this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));}。
 *
 * <p>R196 只有一个 `rx` 类同时覆盖猫与豹猫；端口把它们拆成两个类 ⇒ **同时注入两者**（不是按基类接）。
 * **未游戏验证**。
 */
@Mixin({ Cat.class, Ocelot.class })
public class R196FelineAvoidFireMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$avoidFire(CallbackInfo ci) {
		MiteMoveToFoodItemGoal.install((PathfinderMob) (Object) this, 1); // canonical rp:7
		MiteAvoidFireGoal.install((PathfinderMob) (Object) this);           // canonical rp:8
	}
}
