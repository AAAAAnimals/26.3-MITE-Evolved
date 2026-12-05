package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.spider.Spider;

/**
 * R196 蜘蛛族 4 亚种贴图/体型接线（工单 O-198 · UV-163-R1）。
 *
 * <p><b>canonical 证据</b>：
 * <ul>
 *   <li>注册：{@code bgl.java:46,49,53,71} → {@code RenderDemonSpider(1.0F)} / {@code RenderWoodSpider(0.6F)} /
 *       {@code RenderBlackWidowSpider(0.6F)} / {@code RenderPhaseSpider(0.6F)}；</li>
 *   <li>**四者共用** {@code ModelArachnid}（{@code RenderArachnid.java:4-8}），只有**贴图与体型**不同；</li>
 *   <li>贴图：{@code RenderArachnid.java:11} {@code setTexture(0, "textures/entity/spider/" + getSubtypeName())}，
 *       {@code getSubtypeName()} = {@code wood_spider} / {@code black_widow} / {@code demon_spider} / {@code phase_spider}
 *       （{@code RenderWoodSpider.java:19} / {@code RenderBlackWidowSpider.java:17} / {@code RenderDemonSpider.java:8} / {@code RenderPhaseSpider.java:8}）；</li>
 *   <li>体型：{@code RenderWoodSpider.java:6-11} / {@code RenderBlackWidowSpider.java:6-11} / {@code RenderPhaseSpider.java:3}
 *       施加 {@code glScalef(0.6F)}；{@code RenderDemonSpider.java:4} 为 1.0F（不缩放）；</li>
 *   <li>自发光：原包含 {@code spider/<subtype>_glow.png}（{@code bgm.java:29-38} 自动推导）⇒ 以 {@code EyesLayer} 复刻，
 *       并清掉现代蜘蛛自带的眼睛层（R196 的眼部表现即来自该 glow 贴图）。</li>
 * </ul>
 *
 * <p><b>登记（适配）</b>：现代 {@code SpiderRenderer} 的几何 = 现代蜘蛛模型（对应 R196 的 {@code ModelArachnid} 位置），
 * 因此本类**按 canonical 原值**施加 {@code scaleMultiplier}（demon 1.0 / 其余 0.6）——即 R196 中"恶魔蜘蛛比另外三种大一档"的比值；
 * 若上机观感与 R196 有 1.6.4↔现代模型单位差异，属**待上机确认**项（见报告）。
 */
public class MiteSpiderRenderer<T extends Spider> extends SpiderRenderer<T> {
	public MiteSpiderRenderer(EntityRendererProvider.Context context, Identifier texture, float scaleMultiplier, Identifier glow) {
		super(context);
		this.texture = texture;
		this.scaleMultiplier = scaleMultiplier;
		// R196 的蜘蛛无现代"眼睛层"，只有 <主贴图>_glow.png 的自发光层（bgm.java:29-38）⇒ 替换掉现代眼睛层。
		this.layers.clear();
		this.addLayer(new EyesLayer<LivingEntityRenderState, SpiderModel>(this) {
			@Override
			public RenderType renderType() {
				return RenderTypes.eyes(glow);
			}
		});
	}

	private final Identifier texture;
	private final float scaleMultiplier;

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return this.texture;
	}

	@Override
	protected void scale(LivingEntityRenderState state, PoseStack poseStack) {
		super.scale(state, poseStack);

		if (this.scaleMultiplier != 1.0F) {
			poseStack.scale(this.scaleMultiplier, this.scaleMultiplier, this.scaleMultiplier);
		}
	}
}
