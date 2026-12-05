package com.mite.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

/**
 * R196 亡灵潜行者族渲染器（工单 O-198 · UV-163-R2）。
 *
 * <p><b>canonical 证据</b>：{@code bgl.java:43,44,45,51} → {@code RenderGhoul} / {@code RenderWight} /
 * {@code RenderInvisibleStalker} / {@code RenderShadow}，四者一律 {@code super(new ModelInvisibleStalker(), 0.5F)}
 * （模型 + **影半径 0.5F**）；贴图：{@code RenderGhoul.java:10} {@code textures/entity/ghoul}、
 * {@code RenderWight.java:10} {@code textures/entity/wight}、{@code RenderShadow.java:10} {@code textures/entity/shadow}；
 * **潜行者复用 {@code wight} 贴图** 且 {@code RenderInvisibleStalker.java:24-25} {@code getModelOpacity = 0.05F}。
 *
 * <p><b>0.05 不透明度的端口落法（等价）</b>：R196 由渲染基类以 alpha 混合绘制模型；26.3 的对应钩子是
 * {@code LivingEntityRenderer.getRenderType(...)}（返回 {@code RenderTypes.entityTranslucentCull} 走混合）+
 * {@code getModelTint(state)}（ARGB 乘到模型颜色上）⇒ 本类对潜行者返回
 * {@code RenderTypes.entityTranslucentCull(texture)} 与 alpha = 13/255（= 0.051 ≈ 0.05F，逐值对齐）。
 */
public class MiteInvisibleStalkerRenderer<T extends Mob> extends MobRenderer<T, HumanoidRenderState, MiteInvisibleStalkerModel<HumanoidRenderState>> {
	/** canonical {@code RenderInvisibleStalker.java:25}：{@code return 0.05F;} ⇒ 13/255 ≈ 0.051。 */
	private static final int STALKER_ALPHA = 13;

	private final Identifier texture;
	private final float opacity;

	public MiteInvisibleStalkerRenderer(EntityRendererProvider.Context context, Identifier texture) {
		this(context, texture, 1.0F);
	}

	public MiteInvisibleStalkerRenderer(EntityRendererProvider.Context context, Identifier texture, float opacity) {
		super(context, new MiteInvisibleStalkerModel<>(MiteInvisibleStalkerModel.createBodyLayer().bakeRoot()), 0.5F);   // canonical 0.5F 影半径
		this.texture = texture;
		this.opacity = opacity;
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new HumanoidRenderState();
	}

	@Override
	public void extractRenderState(T entity, HumanoidRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		// canonical bhb:40,304-305 → of:2263-2269：模型 p 来自实体插值攻击挥动。
		// 26.3 ArmedEntityRenderState:51-53；MobRenderer 本身不提取人形挥动字段。
		state.mainArm = entity.getMainArm();
		state.currentSwing = entity.getCurrentSwing();
		state.swingAnimation = entity.getSwingAnimation(partialTicks);
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return this.texture;
	}

	@Override
	protected RenderType getRenderType(HumanoidRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
		if (this.opacity < 1.0F && isBodyVisible) {
			return RenderTypes.entityTranslucentCull(this.texture);
		}

		return super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
	}

	@Override
	protected int getModelTint(HumanoidRenderState state) {
		if (this.opacity < 1.0F) {
			return (STALKER_ALPHA << 24) | 0x00FFFFFF;
		}

		return super.getModelTint(state);
	}
}
