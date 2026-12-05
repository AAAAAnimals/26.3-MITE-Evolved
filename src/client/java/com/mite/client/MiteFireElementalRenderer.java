package com.mite.client;

import com.mite.content.MiteFireElemental;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/**
 * R196 火元素渲染器（工单 O-198 批次 C · UV-163-R4）。
 *
 * <p><b>canonical 证据</b>：
 * <ul>
 *   <li>注册：{@code bgl.java:52} {@code EntityFireElemental -> RenderFireElemental}；</li>
 *   <li>模型/影半径：{@code RenderFireElemental.java:4-6} {@code super(new ModelInvisibleStalker(), 0.5F)}；</li>
 *   <li>贴图槽：{@code RenderFireElemental.java:8-11} {@code setTexture(0, "textures/entity/fire_elemental")}
 *       ⇒ 主贴图 {@code textures/entity/fire_elemental.png}，三参语义下 glow 候选 = {@code fire_elemental_glow.png}；</li>
 *   <li><b>不透明度 = 0.0F</b>：{@code RenderFireElemental.java:18-21}（bytecode 复核 {@code fconst_0}）——
 *       {@code bhb.java:244-262} 在 {@code alpha < 0.99F} 时设 {@code glColor4f(1,1,1,alpha)} +
 *       {@code glDepthMask(false)} + alpha 混合 ⇒ **模型完全不可见且不写深度**；影子的
 *       {@code object_opacity}（{@code bgm.java:131,136}）同样为 0 ⇒ **无影子**。</li>
 *   <li>{@code fire_elemental_glow.png}：R196 原包（{@code MITE Resource Pack 1.6.4.zip}）与
 *       {@code 1.6.4-MITE.jar} **均无此文件**；{@code bgm.java:26-37} 仅在文件存在时注册 glow 层
 *       ⇒ canonical 火元素**没有 glow 层**，整体不可见。</li>
 * </ul>
 *
 * <p><b>端口实现</b>：{@code getRenderType} 恒返回 {@code null}（模型不提交 = alpha 0 且不写深度的等价结果），
 * 影半径 0.0F。实体覆盖 {@code displayFireAnimation()=true}：现代 {@code EntityRenderer} 把它复制到
 * {@code EntityRenderState.displayFireAnimation}，{@code EntityRenderDispatcher} 随后独立提交 FlameFeatureRenderer；
 * 因此身体仍透明，但火焰层恒显，匹配 R196 {@code EntityFireElemental.af():150-152 = true}。
 */
public class MiteFireElementalRenderer
		extends MobRenderer<MiteFireElemental, HumanoidRenderState, MiteInvisibleStalkerModel<HumanoidRenderState>> {

	public MiteFireElementalRenderer(EntityRendererProvider.Context context) {
		// canonical 影半径 0.5F 被 getModelOpacity() = 0.0F 整体抵消（bgm.java:131,136）⇒ 端口直接 0.0F。
		super(context, new MiteInvisibleStalkerModel<>(MiteInvisibleStalkerModel.createBodyLayer().bakeRoot()), 0.0F);
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new HumanoidRenderState();
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return MiteEntityTextures.FIRE_ELEMENTAL;
	}

	@Override
	protected RenderType getRenderType(HumanoidRenderState state, boolean isBodyVisible, boolean forceTransparent,
			boolean appearGlowing) {
		// canonical getModelOpacity = 0.0F ⇒ 不绘制模型（且不写深度）。
		return null;
	}
}
