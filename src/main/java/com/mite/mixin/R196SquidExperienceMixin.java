package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 鱿鱼经验为 0（SF-0063，canonical `sc.java:265-268` {@code getExperienceValue(){return 0;}}）。
 *
 * <p>现代 {@code AgeableWaterCreature.getBaseExperienceReward} 返回 {@code 1 + random.nextInt(3)}（`:33-34`），
 * 鱿鱼继承该默认 ⇒ 击杀会掉 1..3 经验球；R196 的 `sc` 直接覆写为 0 且死亡经验循环按该值发球。
 */
@Mixin(AgeableWaterCreature.class)
public class R196SquidExperienceMixin {
	@Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
	private void mite$noSquidExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
		if ((Object) this instanceof Squid) {
			cir.setReturnValue(0);
		}
	}
}