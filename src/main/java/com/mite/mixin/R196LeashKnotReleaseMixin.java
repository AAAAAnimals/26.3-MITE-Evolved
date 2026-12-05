package com.mite.mixin;

import com.mite.content.R196LeashKnotReleaseSupport;

import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A496: oe:55-65 and yg:53-99, for the canonical empty-main-hand interaction. */
@Mixin(LeashFenceKnotEntity.class)
public abstract class R196LeashKnotReleaseMixin {
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void mite$r196EmptyHandKnot(Player player, InteractionHand hand, Vec3 location,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) {
			return;
		}
		LeashFenceKnotEntity knot = (LeashFenceKnotEntity) (Object) this;
		if (!knot.level().isClientSide()) {
			List<Mob> heldByPlayer = R196LeashKnotReleaseSupport.leashedTo(player);
			if (!heldByPlayer.isEmpty()) {
				// Transfer precedes releasing the knot, including secondary-use input.
				for (Mob mob : heldByPlayer) {
					mob.setLeashedTo(knot, true);
				}
			} else {
				for (Mob mob : R196LeashKnotReleaseSupport.leashedTo(knot)) {
					R196LeashKnotReleaseSupport.release(mob, !player.isCreative());
				}
				knot.discard();
			}
		}
		cir.setReturnValue(InteractionResult.SUCCESS.withoutItem());
	}
}
