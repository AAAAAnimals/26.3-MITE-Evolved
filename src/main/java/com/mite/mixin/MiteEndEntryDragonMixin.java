package com.mite.mixin;

import com.mite.content.MiteEndChunkGenerator;
import com.mite.content.MiteEndEntryState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragon.class)
public abstract class MiteEndEntryDragonMixin {
	/** sk.c:76-79, of.healByPercentage:2364-2373, before the dragon's normal tick. */
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$consumeEntryHeal(CallbackInfo ci) {
		EnderDragon dragon = (EnderDragon) (Object) this;
		if (!(dragon.level() instanceof ServerLevel level)
				|| !(level.getChunkSource().getGenerator() instanceof MiteEndChunkGenerator)
				|| !((MiteEndEntryState) level).mite$consumeDragonHeal()) return;
		float health = dragon.getHealth();
		float maximum = dragon.getMaxHealth();
		if (!dragon.isRemoved() && health > 0.0F && health < maximum) {
			dragon.setHealth(health + maximum * 0.5F);
		}
	}
}
