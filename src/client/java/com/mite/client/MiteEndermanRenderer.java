package com.mite.client;

import net.minecraft.client.model.monster.enderman.EndermanModel;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EnderEyesLayer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * R196 末影人渲染器（UV-163-R8 剩余项 · 自发光层）。
 *
 * <p><b>canonical</b>：
 * <ul>
 *   <li>{@code bgl.java:37} {@code tg.class -> new bgk()}（= RenderEnderman）；</li>
 *   <li>{@code bgk.java:16-18} {@code setTexture(0, "textures/entity/enderman/enderman")}
 *       ⇒ 主贴图 {@code enderman.png}（与 1.6.4 原版逐字节相同，端口沿用 vanilla 贴图）；</li>
 *   <li>glow：{@code bgm.java:26-37} 以 {@code enderman_glow.png} 存在为准注册，{@code bhb.java:225-239}
 *       以 lightmap {@code 15728880} 再画一遍 ⇒ R196 末影人的自发光 = 整模型 glow 覆盖层；</li>
 *   <li>携带方块：{@code bgk.java:36-58} 自绘（非独立层）⇒ 端口保留现代 {@code CarriedBlockLayer}，
 *       只替换眼睛层。</li>
 * </ul>
 *
 * <p><b>端口落法</b>：现代 {@code EndermanRenderer} 自带 {@code EnderEyesLayer}（{@code enderman_eyes.png}）；
 * R196 没有独立眼睛贴图（glow 覆盖层包含眼部），故移除该层并以 {@code RenderTypes.eyes(enderman_glow.png)}
 * 替换。{@code CarriedBlockLayer} 保留（对应 canonical 的携带方块绘制）。
 * <b>待上机确认</b>：glow 贴图与 26.3 末影人模型 UV 的对齐。
 */
public class MiteEndermanRenderer extends EndermanRenderer {
	public MiteEndermanRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.layers.removeIf(layer -> layer instanceof EnderEyesLayer);
		this.addLayer(new EyesLayer<EndermanRenderState, EndermanModel<EndermanRenderState>>(this) {
			@Override
			public RenderType renderType() {
				return RenderTypes.eyes(MiteEntityTextures.ENDERMAN_GLOW);
			}
		});
	}
}
