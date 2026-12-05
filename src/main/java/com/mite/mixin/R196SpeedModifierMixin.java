package com.mite.mixin;

import com.mite.content.MiteStatusResistance;
import com.mite.food.MiteFoodData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class R196SpeedModifierMixin {
	/** R196 uc:53-56: apply the three factors to the speed read by ground travel. */
	@Inject(method = "getSpeed", at = @At("RETURN"), cancellable = true, require = 1)
	private void mite$r196WalkSpeed(CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		cir.setReturnValue(cir.getReturnValueF() * mite$foodSpeedFactor(self)
				* MiteStatusResistance.speedModifier(self)
				* MiteStatusResistance.speedBoostOrSlowDownFactor(self));
	}

	/** R196 uf:677-686: jumping movement applies food and status, not boot Speed. */
	@Inject(method = "getFlyingSpeed", at = @At("RETURN"), cancellable = true, require = 1)
	private void mite$r196AirSpeed(CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (!self.getAbilities().flying) {
			cir.setReturnValue(cir.getReturnValueF() * mite$foodSpeedFactor(self)
					* MiteStatusResistance.speedBoostOrSlowDownFactor(self));
		}
	}

	@Unique
	private static float mite$foodSpeedFactor(Player player) {
		return player.getFoodData() instanceof MiteFoodData food && !food.mite$stats().hasFoodEnergy() ? 0.75F : 1.0F;
	}
}
