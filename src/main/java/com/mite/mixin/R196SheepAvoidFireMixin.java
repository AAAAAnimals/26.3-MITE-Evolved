package com.mite.mixin;

import com.mite.content.MiteAvoidFireGoal;
import com.mite.content.MiteMoveToFoodItemGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.sheep.Sheep;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237 第三步：R196 {@code rz}（羊）经 {@code EntityLivestock → rp:8} 装配
 * {@code this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));}。**未游戏验证**。
 */
@Mixin(Sheep.class)
public class R196SheepAvoidFireMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$avoidFire(CallbackInfo ci) {
		MiteMoveToFoodItemGoal.install((PathfinderMob) (Object) this, 1); // canonical rp:7
		MiteAvoidFireGoal.install((PathfinderMob) (Object) this);           // canonical rp:8
	}
}
