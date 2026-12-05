package com.mite.mixin;

import com.mite.content.R196LeashKnotReleaseSupport;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A497: ordinary Cow only; rp:259-270 delegates empty hand to og:1179-1190. */
@Mixin(Mob.class)
public abstract class R196LeashedMobReleaseMixin {
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void mite$r196EmptyHandMob(Player player, InteractionHand hand, Vec3 location,
			CallbackInfoReturnable<InteractionResult> cir) {
		Entity self = (Entity) (Object) this;
		if (!(self instanceof Cow mob) || !self.isAlive() || hand != InteractionHand.MAIN_HAND
				|| !player.getItemInHand(hand).isEmpty()) {
			return;
		}
		Entity holder = mob.getLeashHolder();
		if (mob.isLeashed() && holder != null && (!(holder instanceof Player) || holder == player)) {
			if (!mob.level().isClientSide()) {
				R196LeashKnotReleaseSupport.release(mob, !player.isCreative());
			}
			cir.setReturnValue(InteractionResult.SUCCESS.withoutItem());
		} else {
			// Finish this empty-hand Mob interaction, as og's false result does.
			// Do not fall through to secondary-use transfers or mobInteract:
			// LivestockMixin initializes livestock before testing its food gate.
			cir.setReturnValue(InteractionResult.PASS);
		}
	}
}
