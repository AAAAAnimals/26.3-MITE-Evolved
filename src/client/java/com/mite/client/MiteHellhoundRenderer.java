package com.mite.client;

import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.WolfArmorLayer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * R196 地狱犬渲染（canonical {@code RenderHellhound extends bhe}，注册 {@code bgl:47}）。
 *
 * <ul>
 *   <li>主纹理 = {@code textures/entity/hellhound/hellhound}（{@code RenderHellhound.setTextures():16}）；</li>
 *   <li>**自发光层**：R196 的 {@code bgm.setTextures(int,String)} 会**以主路径为基**推导 {@code <path>_glow.png}
 *       并存入 {@code textures_glowing[i]}（{@code bgm:22-38}），命中资源包内的
 *       {@code textures/entity/hellhound/hellhound_glow.png} ⇒ {@code bhb.renderModelGlowing}（{@code bhb:225-238}）
 *       在**满亮度**下再画一遍该模型（{@code GL11.glDepthMask(!invisible)} + lightmap 15728880）。现代无对应层 ⇒
 *       以 {@code EyesLayer} + {@code RenderTypes.eyes}（满亮度）复刻；</li>
 *   <li>**无项圈**：{@code RenderHellhound.a(of,int):23-26} 恒 -1（且 R196 地狱犬不可驯服）⇒ 清掉现代项圈层。</li>
 * </ul>
 *
 * <p>**登记**：① 现代 {@code WolfArmorLayer} 保留不动（R196 无狼铠）；
 * ② R196 {@code agm} 的 glow 与主模型同一次模型绘制（同一 pose），本层以现代 layer 机制在同 pose 下补画，等价；
 * ③ 贴图**复用 A 窗已拷入的原包字节**（`assets/mite/textures/entity/hellhound/*.png`），未自造。
 */
public class MiteHellhoundRenderer extends WolfRenderer {
	/** R196 {@code RenderHellhound.setTextures():16}。 */
	private static final Identifier HELLHOUND = Identifier.fromNamespaceAndPath("mite", "textures/entity/hellhound/hellhound.png");
	/** R196 {@code bgm:32} 的自发光对应贴图（`<主路径>_glow.png`）。 */
	private static final RenderType HELLHOUND_GLOW =
			RenderTypes.eyes(Identifier.fromNamespaceAndPath("mite", "textures/entity/hellhound/hellhound_glow.png"));

	public MiteHellhoundRenderer(EntityRendererProvider.Context context) {
		super(context);
		// 地狱犬无项圈（canonical a(of,int) 恒 -1）；清掉现代项圈层后补自发光层。
		this.layers.clear();
		this.addLayer(new WolfArmorLayer(this, context.getModelSet(), context.getEquipmentRenderer()));
		this.addLayer(new EyesLayer<WolfRenderState, WolfModel>(this) {
			@Override
			public RenderType renderType() {
				return HELLHOUND_GLOW;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(WolfRenderState state) {
		return HELLHOUND;
	}
}
