package com.mite.mixin;

import com.mite.food.MiteFoodData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** ni.performEffect:89饥饿效果每tick 0.025F*(amplifier+1)，不是现代0.005F。 */
@Mixin(targets = "net.minecraft.world.effect.HungerMobEffect")
public class HungerEffectMixin {
	@Redirect(method = "applyEffectTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;causeFoodExhaustion(F)V"))
	private void mite$hungerEffect(Player player, float ignored,
			net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity mob, int amplifier) {
		if (!player.isSpectator() && !player.getAbilities().instabuild && !player.getAbilities().invulnerable
				&& player.getFoodData() instanceof MiteFoodData food) {
			food.mite$stats().addHunger(0.025F * (amplifier + 1));
		}
	}
}
