package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mite.content.MiteEarthElemental;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/**
 * R196 土元素 / 黏土傀儡渲染器（工单 O-198 批次 C · UV-163-R4）。
 *
 * <p><b>canonical 证据</b>：
 * <ul>
 *   <li>注册：{@code bgl.java:55} {@code EntityEarthElemental -> RenderEarthElemental}，
 *       {@code bgl.java:68} {@code EntityClayGolem -> RenderEarthElemental}（**同一渲染器**）；</li>
 *   <li>模型/影半径：{@code RenderEarthElemental.java:13-15} {@code super(new ModelInvisibleStalker(), 0.5F)}；</li>
 *   <li>10 个贴图槽：{@code RenderEarthElemental.java:2-11} 常量 + {@code :32-43} {@code setTextures()}
 *       ⇒ {@code textures/entity/earth_elemental/<material>/earth_elemental_<material>[_magma].png}，
 *       黏土为 {@code clay/earth_elemental_clay{,_hardened}.png}；</li>
 *   <li>槽位选择：{@code RenderEarthElemental.java:45-72} —— 黏土 8/9，其余
 *       STONE 0/1、OBSIDIAN 2/3、NETHERRACK 4/5、END_STONE 6/7（`_NORMAL` 偶、`_MAGMA` 奇），未知类型兜底 7；</li>
 *   <li>自发光：{@code RenderEarthElemental.java:17-29} 三参 {@code setTexture(index, path, glow_path)}，
 *       {@code bgm.java:26-37} 以 {@code glow_path + "_glow.png"} 存在为准注册 ⇒ 普通质地用
 *       {@code earth_elemental_glow.png}、岩浆质地用 {@code earth_elemental_magma_glow.png}，
 *       黏土（槽 8/9）canonical 第三参为 {@code textures/entity/earth_elemental/earth_elemental}
 *       ⇒ 亦为 {@code earth_elemental_glow.png}；</li>
 *   <li>glow 绘制：{@code bhb.java:225-239} {@code renderModelGlowing} —— 独立一次模型绘制 +
 *       lightmap {@code 15728880}（全亮）。</li>
 * </ul>
 *
 * <p><b>适配登记</b>：网格复用现代经典 biped（{@code ModelLayers.ZOMBIE}，64×32，与
 * {@code ModelInvisibleStalker extends bbj(…,64,32)} 同布局）——与 UV-163-R2 潜行者族同一适配，
 * 便于逐行复刻 {@code ModelInvisibleStalker} 的摆臂动画。
 */
public class MiteEarthElementalRenderer<T extends MiteEarthElemental>
		extends MobRenderer<T, MiteEarthElementalRenderState, MiteInvisibleStalkerModel<MiteEarthElementalRenderState>> {

	/** {@code RenderEarthElemental.java:32-43} 的 10 槽，顺序即 canonical 槽位索引。 */
	private static final Identifier[] TEXTURES = {
			MiteEntityTextures.EARTH_ELEMENTAL_STONE,          // 0 STONE_NORMAL
			MiteEntityTextures.EARTH_ELEMENTAL_STONE_MAGMA,    // 1 STONE_MAGMA
			MiteEntityTextures.EARTH_ELEMENTAL_OBSIDIAN,       // 2 OBSIDIAN_NORMAL
			MiteEntityTextures.EARTH_ELEMENTAL_OBSIDIAN_MAGMA, // 3 OBSIDIAN_MAGMA
			MiteEntityTextures.EARTH_ELEMENTAL_NETHERRACK,     // 4 NETHERRACK_NORMAL
			MiteEntityTextures.EARTH_ELEMENTAL_NETHERRACK_MAGMA, // 5 NETHERRACK_MAGMA
			MiteEntityTextures.EARTH_ELEMENTAL_END_STONE,      // 6 END_STONE_NORMAL
			MiteEntityTextures.EARTH_ELEMENTAL_END_STONE_MAGMA, // 7 END_STONE_MAGMA
			MiteEntityTextures.EARTH_ELEMENTAL_CLAY,           // 8 CLAY_NORMAL
			MiteEntityTextures.EARTH_ELEMENTAL_CLAY_HARDENED,  // 9 CLAY_HARDENED
	};

	/** canonical 第三参 {@code glow_path}（{@code RenderEarthElemental.java:19-27}）对应的 glow 表。 */
	private static final Identifier[] GLOWS = {
			MiteEntityTextures.EARTH_ELEMENTAL_GLOW,           // 0
			MiteEntityTextures.EARTH_ELEMENTAL_MAGMA_GLOW,     // 1
			MiteEntityTextures.EARTH_ELEMENTAL_GLOW,           // 2
			MiteEntityTextures.EARTH_ELEMENTAL_MAGMA_GLOW,     // 3
			MiteEntityTextures.EARTH_ELEMENTAL_GLOW,           // 4
			MiteEntityTextures.EARTH_ELEMENTAL_MAGMA_GLOW,     // 5
			MiteEntityTextures.EARTH_ELEMENTAL_GLOW,           // 6
			MiteEntityTextures.EARTH_ELEMENTAL_MAGMA_GLOW,     // 7
			MiteEntityTextures.EARTH_ELEMENTAL_GLOW,           // 8 clay normal
			MiteEntityTextures.EARTH_ELEMENTAL_GLOW,           // 9 clay hardened
	};

	public MiteEarthElementalRenderer(EntityRendererProvider.Context context) {
		super(context, new MiteInvisibleStalkerModel<>(MiteInvisibleStalkerModel.createBodyLayer().bakeRoot()), 0.5F);   // canonical 0.5F
		this.addLayer(new GlowLayer(this));
	}

	@Override
	public MiteEarthElementalRenderState createRenderState() {
		return new MiteEarthElementalRenderState();
	}

	@Override
	public void extractRenderState(T entity, MiteEarthElementalRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.currentSwing = entity.getCurrentSwing();
		state.swingAnimation = entity.getSwingAnimation(partialTicks);

		// canonical getTextures:45-72 的槽位（未知类型兜底 7 = END_STONE_MAGMA）。
		int index = entity.getRenderTypeIndex();
		state.textureIndex = index >= 0 && index < TEXTURES.length ? index : 7;
		state.glow = GLOWS[state.textureIndex];
		if (entity.isMagma()) {
			state.lightCoords = LightCoordsUtil.smoothPack(
					Math.max(LightCoordsUtil.smoothBlock(state.lightCoords), 80),
					Math.max(LightCoordsUtil.smoothSky(state.lightCoords), 80));
		}
	}

	@Override
	public Identifier getTextureLocation(MiteEarthElementalRenderState state) {
		return TEXTURES[state.textureIndex];
	}

	/**
	 * canonical {@code bhb.java:225-239} {@code renderModelGlowing}：用 glow 贴图再画一遍模型，
	 * lightmap 固定 {@code 15728880}（{@code LightCoordsUtil.FULL_BRIGHT}）。
	 */
	private static final class GlowLayer
			extends RenderLayer<MiteEarthElementalRenderState, MiteInvisibleStalkerModel<MiteEarthElementalRenderState>> {
		GlowLayer(RenderLayerParent<MiteEarthElementalRenderState,
				MiteInvisibleStalkerModel<MiteEarthElementalRenderState>> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords,
				MiteEarthElementalRenderState state, float yRot, float xRot) {
			if (state.glow == null) {
				return;
			}

			submitNodeCollector.order(1).submitModel(this.getParentModel(), state, poseStack,
					RenderTypes.eyes(state.glow), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					state.outlineColor);
		}
	}
}
