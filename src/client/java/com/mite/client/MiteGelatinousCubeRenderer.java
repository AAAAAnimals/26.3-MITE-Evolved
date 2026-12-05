package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mite.content.MiteGelatinousCube;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractCubeMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.cubemob.Slime;

/**
 * R196 凝胶立方体族渲染器（工单 O-202 · UV-163-R6）。
 *
 * <p><b>canonical 证据</b>：
 * <ul>
 *   <li>注册：{@code bgl.java:56-59} jelly/blob/ooze/pudding，{@code bgl.java:72} 原版 slime，一律
 *       {@code new RenderGelatinousCube(new ModelGelatinousCube(16), new ModelGelatinousCube(0), 0.25F)}；</li>
 *   <li>**两遍**：{@code RenderGelatinousCube.shouldRenderPass:25-44} —— pass 0 切到外壳模型
 *       {@code ModelGelatinousCube(0)}，{@code glEnable(GL_BLEND)} + {@code glBlendFunc(770, 771)}
 *       绘制半透明外壳；pass 1 关闭混合并结束。主模型（{@code ModelGelatinousCube(16)}：内层 6³ + 双眼 + 嘴）
 *       在此之前以普通 alpha test 绘制（{@code bhb.java:104}），即「内实外透」；</li>
 *   <li>贴图：{@code RenderGelatinousCube.java:4-8,16-23} 五槽
 *       {@code slime/{slime,jelly,blob,ooze,pudding}.png}；选择顺序 {@code getTextures:54-58}
 *       = slime 0 / jelly 1 / blob 2 / ooze 3 / 其余 4；</li>
 *   <li>挤压：{@code scaleGelatinousCube:46-52} 与 26.3
 *       {@code AbstractCubeMobRenderer.applySizeAndSquish} 逐值同式
 *       （{@code squish/(size*0.5F+1)}、{@code 1/(that+1)}、{@code scale(w*size, 1/w*size, w*size)}）⇒ 直接复用基类；</li>
 *   <li>影半径：构造参数 {@code 0.25F}（{@code bgl.java:56-59}）⇒ {@code AbstractCubeMobRenderer} 的
 *       {@code size * 0.25F} 同源。</li>
 * </ul>
 *
 * <p><b>适配登记</b>：canonical 的「主模型 + pass 0 外壳」在 26.3 落为「主模型（内层）+ {@code ShellLayer}
 * （外壳，{@code entityTranslucentCull}）」，提交顺序 {@code order(1)} 与 canonical 的 pass 顺序一致。
 */
public class MiteGelatinousCubeRenderer<T extends Slime>
		extends AbstractCubeMobRenderer<T, MiteGelatinousCubeRenderState, MiteGelatinousCubeModel> {

	/** {@code RenderGelatinousCube.java:4-8} 的 0..4 槽。 */
	private static final Identifier[] TEXTURES = {
			MiteEntityTextures.SLIME,
			MiteEntityTextures.SLIME_JELLY,
			MiteEntityTextures.SLIME_BLOB,
			MiteEntityTextures.SLIME_OOZE,
			MiteEntityTextures.SLIME_PUDDING,
	};

	public MiteGelatinousCubeRenderer(EntityRendererProvider.Context context) {
		super(context, new MiteGelatinousCubeModel(MiteGelatinousCubeModel.createInnerLayer().bakeRoot()));
		this.addLayer(new ShellLayer(this, new MiteGelatinousCubeShellModel(
				MiteGelatinousCubeShellModel.createShellLayer().bakeRoot())));
	}

	@Override
	public MiteGelatinousCubeRenderState createRenderState() {
		return new MiteGelatinousCubeRenderState();
	}

	@Override
	public void extractRenderState(T entity, MiteGelatinousCubeRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		// RenderGelatinousCube.getTextures:54-58；原版史莱姆（非 Mite 类）落在槽 0。
		state.textureIndex = entity instanceof MiteGelatinousCube cube ? cube.textureSlot() : 0;
	}

	@Override
	public Identifier getTextureLocation(MiteGelatinousCubeRenderState state) {
		return TEXTURES[state.textureIndex];
	}

	@Override
	protected RenderType getRenderType(MiteGelatinousCubeRenderState state, boolean isBodyVisible,
			boolean forceTransparent, boolean appearGlowing) {
		// canonical：不可见时不绘制任何模型（shouldRenderPass:26-28 直接 0）。
		return isBodyVisible ? RenderTypes.entityCutout(this.getTextureLocation(state)) : null;
	}

	/** canonical {@code shouldRenderPass:30-36} 的 pass 0（半透明外壳）。 */
	private static final class ShellLayer
			extends RenderLayer<MiteGelatinousCubeRenderState, MiteGelatinousCubeModel> {
		private final MiteGelatinousCubeShellModel model;

		ShellLayer(RenderLayerParent<MiteGelatinousCubeRenderState, MiteGelatinousCubeModel> parent,
				MiteGelatinousCubeShellModel model) {
			super(parent);
			this.model = model;
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords,
				MiteGelatinousCubeRenderState state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}

			submitNodeCollector.order(1).submitModel(this.model, state, poseStack,
					RenderTypes.entityTranslucentCull(TEXTURES[state.textureIndex]), lightCoords,
					LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.outlineColor);
		}
	}
}
