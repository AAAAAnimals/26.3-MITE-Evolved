package com.mite.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** bfj:63-90, bgw:177-204,304-351: use sprite-local foil coordinates, not item-atlas coordinates. */
@Mixin(ItemFeatureRenderer.class)
abstract class R196ItemGlintMixin extends RenderTypeFeatureRenderer<ItemFeatureRenderer.Submit> {
	@Shadow private QuadInstance quadInstance;

	@Inject(method = "prepareMainSubmit", at = @At("HEAD"), cancellable = true)
	private void mite$prepareLegacyFoil(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
		if (submit.foilType() != ItemStackRenderState.FoilType.STANDARD) return;
		this.quadInstance.setLightCoords(submit.lightCoords());
		this.quadInstance.setOverlayCoords(submit.overlayCoords());
		boolean gui = submit.displayContext() == ItemDisplayContext.GUI;
		PoseStack.Pose pose = submit.pose();
		Vector3f pos = new Vector3f();
		Vector3f normal = new Vector3f();
		for (BakedQuad quad : submit.quads()) {
			BakedQuad.MaterialInfo material = quad.materialInfo();
			var sprite = material.sprite();
			int tint = material.tintIndex();
			this.quadInstance.setColor(tint >= 0 && tint < submit.tintLayers().length ? submit.tintLayers()[tint] : -1);
			VertexConsumer buffer = this.getVertexBuilder(material.itemGlintSpecialRenderType());
			pose.transformNormal(quad.direction().getUnitVec3f(), normal);
			for (int i = 0; i < BakedQuad.VERTEX_COUNT; i++) {
				pose.pose().transformPosition(quad.position(i), pos);
				long uv = quad.packedUV(i);
				float u = UVPair.unpackU(uv), v = UVPair.unpackV(uv);
				buffer.addVertex(pos.x(), pos.y(), pos.z(), this.quadInstance.getColor(i), u, v,
						this.quadInstance.overlayCoords(), this.quadInstance.getLightCoordsWithEmission(i, material.lightEmission()),
						normal.x(), normal.y(), normal.z());
				float localU = (u - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
				float localV = (v - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
				buffer.setUv3(Math.clamp(localU, 0.0F, 1.0F) + (gui ? 8.0F : 4.0F), Math.clamp(localV, 0.0F, 1.0F));
			}
		}
		ci.cancel();
	}
}
