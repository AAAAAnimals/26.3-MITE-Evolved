package com.mite.mixin;

import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.monster.Creeper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AI-A17：R196 {@code tf.java:14} 只有 {@code new pk(this, rx.class, 6.0F, 1.0, 1.2)}（避豹猫）；
 * 现代 Creeper.java:68 额外的 Cat 回避为残留 ⇒ 摘除全部 AvoidEntityGoal，按 tf:14 重加 Ocelot(3,6,1.0,1.2)。
 */
@Mixin(Creeper.class)
public abstract class R196CreeperAvoidMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196AvoidOnlyOcelot(CallbackInfo ci) {
		Creeper self = (Creeper) (Object) this;
		var goals = ((MobGoalSelectorAccessor) self).mite$goalSelector();
		goals.removeAllGoals(goal -> goal instanceof AvoidEntityGoal<?>);
		goals.addGoal(3, new AvoidEntityGoal<>(self, Ocelot.class, 6.0F, 1.0, 1.2));
	}
}
