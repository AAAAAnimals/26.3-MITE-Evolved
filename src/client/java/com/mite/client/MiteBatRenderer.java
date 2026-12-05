package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ambient.Bat;

/**
 * R196 bat family renderer (bga.java). Uses the legacy 64x64 model baz (MiteLegacyBatModel) so the
 * R196 vampire/nightwing textures map correctly; scale = 0.35F * getScaleFactor() (bga.java:39-42,
 * applied in the same pre-translate slot as 1.6.4 preRenderCallback). Glow layers from the R196 pack.
 */
public class MiteBatRenderer extends MobRenderer<Bat, BatRenderState, MiteLegacyBatModel> {
	private final Identifier texture;
	private final float scaleMultiplier;

	public MiteBatRenderer(EntityRendererProvider.Context context, Identifier texture, float scaleMultiplier) {
		super(context, new MiteLegacyBatModel(MiteLegacyBatModel.createBodyLayer().bakeRoot()), 0.25F);
		this.texture = texture;
		this.scaleMultiplier = scaleMultiplier;
	}

	public MiteBatRenderer(EntityRendererProvider.Context context, Identifier texture, float scaleMultiplier, Identifier glow) {
		this(context, texture, scaleMultiplier);
		this.addLayer(new EyesLayer<BatRenderState, MiteLegacyBatModel>(this) {
			@Override
			public RenderType renderType() {
				return RenderTypes.eyes(glow);
			}
		});
	}

	@Override
	public Identifier getTextureLocation(BatRenderState state) {
		return this.texture;
	}

	@Override
	public BatRenderState createRenderState() {
		return new BatRenderState();
	}

	@Override
	public void extractRenderState(Bat entity, BatRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.isResting = entity.isResting();
	}

	@Override
	protected void scale(BatRenderState state, PoseStack poseStack) {
		float s = 0.35F * this.scaleMultiplier;
		poseStack.scale(s, s, s);
	}
}
