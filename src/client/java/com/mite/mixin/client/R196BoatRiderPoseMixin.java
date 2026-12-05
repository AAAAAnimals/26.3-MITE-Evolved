package com.mite.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 bbj:109-117: straight seated legs at -2pi/5, with no modern leg roll. */
@Mixin(HumanoidModel.class)
public abstract class R196BoatRiderPoseMixin {
	@Shadow @Final public ModelPart rightLeg;
	@Shadow @Final public ModelPart leftLeg;

	@Inject(method = "setupAnim", at = @At("TAIL"))
	private void mite$r196BoatSitting(HumanoidRenderState state, CallbackInfo ci) {
		if (!(state instanceof AvatarRenderState avatar) || !state.isPassenger) return;
		var level = Minecraft.getInstance().level;
		var player = level == null ? null : level.getEntity(avatar.id);
		if (player == null || !(player.getVehicle() instanceof AbstractBoat)) return;
		this.rightLeg.xRot = this.leftLeg.xRot = (float) (-Math.PI * 2.0 / 5.0);
		this.rightLeg.yRot = (float) (Math.PI / 10);
		this.leftLeg.yRot = (float) (-Math.PI / 10);
		this.rightLeg.zRot = this.leftLeg.zRot = 0.0F;
	}
}
