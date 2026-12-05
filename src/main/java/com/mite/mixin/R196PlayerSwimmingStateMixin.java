package com.mite.mixin;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 uf/of keep a vertical 1.8-high body in water; there is no sprint-swim flag or pitch-driven swimming branch. */
@Mixin(Player.class)
public abstract class R196PlayerSwimmingStateMixin {
	@Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
	private void mite$r196VerticalSwimming(CallbackInfo ci) {
		Player player = (Player) (Object) this;
		player.setSwimming(false);
		// updatePlayerPose returns early when even its low pose collides with the hull.
		// Clear a pose inherited from the previous tick before that early return can retain it.
		if (player.getPose() == Pose.SWIMMING) player.setPose(Pose.STANDING);
		ci.cancel();
	}

	/** The host can also choose SWIMMING as a collision fallback without setting the swim flag. */
	@ModifyArg(method = "updatePlayerPose", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;setPose(Lnet/minecraft/world/entity/Pose;)V"), index = 0)
	private Pose mite$r196NoHorizontalPose(Pose pose) {
		return pose == Pose.SWIMMING ? Pose.STANDING : pose;
	}
}
