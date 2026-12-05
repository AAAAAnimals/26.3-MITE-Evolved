package com.mite.mixin.client;

import com.mite.content.MiteR196ItemRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** bfl:2713 -> xl:139-165. Event 2005 is silent and uses yc.f. */
@Mixin(LevelEventHandler.class)
public abstract class W02BoneMealLevelEventMixin {
	@Shadow @Final private ClientLevel level;

	@Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
	private void mite$r196FertilizerEvent(int eventType, BlockPos pos, int data, CallbackInfo ci) {
		if (eventType != 2005) return;
		java.util.Random random = MiteR196ItemRandom.RANDOM;
		var state = this.level.getBlockState(pos);
		double height = state.isAir() ? 1.0 : state.getShape(this.level, pos).max(net.minecraft.core.Direction.Axis.Y);
		if (!Double.isFinite(height)) height = 1.0;
		int count = data == 0 ? 15 : data;
		for (int i = 0; i < count; i++) {
			double vx = random.nextGaussian() * 0.02;
			double vy = random.nextGaussian() * 0.02;
			double vz = random.nextGaussian() * 0.02;
			this.level.addParticle(ParticleTypes.HAPPY_VILLAGER,
					pos.getX() + random.nextFloat(), pos.getY() + random.nextFloat() * height,
					pos.getZ() + random.nextFloat(), vx, vy, vz);
		}
		ci.cancel();
	}
}
