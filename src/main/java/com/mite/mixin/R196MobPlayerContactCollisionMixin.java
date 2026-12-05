package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep mob/player contact eligibility and suppress only the post-contact push impulse, as in R196. */
@Mixin(Entity.class)
public abstract class R196MobPlayerContactCollisionMixin {
	@Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
	private void mite$noMobPlayerBounce(Entity other, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if ((self instanceof Mob && other instanceof Player) || (self instanceof Player && other instanceof Mob)) {
			ci.cancel();
		}
	}
}
