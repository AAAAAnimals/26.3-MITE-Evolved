package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteBoatLanding;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public class R196BoatLandingSupportMixin {
	@ModifyReturnValue(method = "collide", at = @At("RETURN"))
	private Vec3 mite$restOnRisingHull(Vec3 collided, Vec3 requested) {
		Entity self = (Entity) (Object) this;
		return self instanceof LocalPlayer ? MiteBoatLanding.support(self, requested, collided) : collided;
	}
}
