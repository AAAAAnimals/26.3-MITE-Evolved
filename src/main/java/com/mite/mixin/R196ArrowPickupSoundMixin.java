package com.mite.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** uh:598-609: successful pickup broadcasts one pitch sampled on the server arrow's RNG. */
@Mixin(AbstractArrow.class)
public class R196ArrowPickupSoundMixin {
	@Inject(method = "playerTouch", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;take(Lnet/minecraft/world/entity/Entity;I)V"))
	private void mite$serverPickupSound(Player player, CallbackInfo ci) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		if (self instanceof Arrow) {
			float pitch = ((self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F;
			self.playSound(SoundEvents.ITEM_PICKUP, 0.2F, pitch);
		}
	}
}
