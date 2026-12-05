package com.mite.mixin;

import com.mite.content.MiteLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 of.aT:1351-1353: players use uf.getHealthLimit, other living entities use their attribute. */
@Mixin(LivingEntity.class)
public class R196PlayerMaxHealthMixin {
	@Inject(method = "getMaxHealth", at = @At("HEAD"), cancellable = true)
	private void mite$playerHealthLimit(CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof Player player) {
			cir.setReturnValue((float) MiteLevel.healthLimit(player.experienceLevel));
		}
	}
}
