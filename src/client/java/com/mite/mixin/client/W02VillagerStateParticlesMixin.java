package com.mite.mixin.client;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ub.handleHealthUpdate/generateRandomParticles:473-500, client entity RNG and float arithmetic. */
@Mixin(Villager.class)
public abstract class W02VillagerStateParticlesMixin {
	@Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true)
	private void mite$r196VillagerParticles(byte state, CallbackInfo ci) {
		if (state == com.mite.content.MiteVillageVillager.BREED_READY_EVENT) {
			((com.mite.content.MiteVillageVillager) this).mite$showBreedReadiness();
			ci.cancel();
			return;
		}
		if (state != 12 && state != 13 && state != 14) return;
		Villager self = (Villager) (Object) this;
		var particle = state == 12 ? ParticleTypes.HEART : state == 13 ? ParticleTypes.ANGRY_VILLAGER : ParticleTypes.HAPPY_VILLAGER;
		for (int i = 0; i < 5; i++) {
			double dx = self.getRandom().nextGaussian() * 0.02;
			double dy = self.getRandom().nextGaussian() * 0.02;
			double dz = self.getRandom().nextGaussian() * 0.02;
			double x = self.getX() + self.getRandom().nextFloat() * self.getBbWidth() * 2.0F - self.getBbWidth();
			double y = self.getY() + 1.0 + self.getRandom().nextFloat() * self.getBbHeight();
			double z = self.getZ() + self.getRandom().nextFloat() * self.getBbWidth() * 2.0F - self.getBbWidth();
			self.level().addParticle(particle, x, y, z, dx, dy, dz);
		}
		ci.cancel();
	}
}
