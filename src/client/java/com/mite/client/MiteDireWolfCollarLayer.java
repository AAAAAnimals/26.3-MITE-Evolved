package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;

/**
 * R196 恐狼项圈层（canonical {@code bhy.a(sf,int,float):23-30}）：主纹理槽 3 = {@code textures/entity/dire_wolf/collar}
 * （{@code RenderDireWolf.setTextures:15}），**按染料色着色**（{@code rz.bp[cd()]} 的 RGB），且**仅已驯服**（{@code bT()}）时绘制。
 *
 * <p>现代 {@code WolfCollarLayer} 把项圈贴图**硬编码**为 {@code minecraft:textures/entity/wolf/wolf_collar.png}
 * ⇒ 本层独立绘制 MITE 原包贴图（**复用 A 窗已拷入的原包字节**，不自造占位）。R196 无幼体专用项圈贴图 ⇒ 婴儿同贴图。
 */
public class MiteDireWolfCollarLayer extends RenderLayer<WolfRenderState, WolfModel> {
	/** R196 {@code RenderDireWolf.setTextures():15} → {@code assets/mite/textures/entity/dire_wolf/collar.png}。 */
	private static final Identifier COLLAR = Identifier.fromNamespaceAndPath("mite", "textures/entity/dire_wolf/collar.png");

	public MiteDireWolfCollarLayer(RenderLayerParent<WolfRenderState, WolfModel> renderer) {
		super(renderer);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, WolfRenderState state,
			float yRot, float xRot) {
		DyeColor collarColor = state.collarColor;   // 现代：仅 isTame() 时非 null（对应 R196 bT()）

		if (collarColor != null && !state.isInvisible) {
			submitNodeCollector.order(1)
					.submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityCutout(COLLAR), lightCoords,
							OverlayTexture.NO_OVERLAY, collarColor.getTextureDiffuseColor(), null, state.outlineColor);
		}
	}
}
