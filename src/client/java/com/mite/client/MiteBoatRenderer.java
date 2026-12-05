package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.boat.Boat;

/** R196 bgc: hull rotation and damage rocking, without modern paddles/water patch/bubble roll. */
public final class MiteBoatRenderer extends EntityRenderer<Boat, BoatRenderState> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("mite", "textures/entity/boat_r196.png");
	private final MiteBoatModel model = new MiteBoatModel(MiteBoatModel.createBodyLayer().bakeRoot());

	public MiteBoatRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.5F;
	}

	@Override public BoatRenderState createRenderState() { return new BoatRenderState(); }

	@Override
	public void extractRenderState(Boat boat, BoatRenderState state, float partialTick) {
		super.extractRenderState(boat, state, partialTick);
		state.yRot = boat.getYRot(partialTick);
		state.hurtTime = boat.getHurtTime() - partialTick;
		state.damageTime = Math.max(boat.getDamage() - partialTick, 0.0F);
		state.hurtDir = boat.getHurtDir();
	}

	@Override
	public void submit(BoatRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		// Legacy sq stores posY at bbox.minY + N, N=height/2=0.3; modern Entity stores bbox.minY.
		pose.translate(0.0F, 0.3F, 0.0F);
		pose.rotateDegrees(Axis.YP, 180.0F - state.yRot);
		if (state.hurtTime > 0.0F) {
			pose.rotateDegrees(Axis.XP, Mth.sin(state.hurtTime) * state.hurtTime * state.damageTime / 10.0F * state.hurtDir);
		}
		pose.scale(-1.0F, -1.0F, 1.0F);
		collector.submitModel(this.model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
