package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.layers.WolfArmorLayer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.resources.Identifier;

/**
 * R196 恐狼渲染（canonical {@code RenderDireWolf extends bhy}，注册 {@code bgl:48}）：
 * <ul>
 *   <li>主纹理按状态选：**已驯服**（{@code bT()}）→ {@code dire_wolf/tame}；否则**发怒**（{@code looksAngry()}）→
 *       {@code dire_wolf/angry}；否则 {@code dire_wolf/neutral}（{@code bhy.a(sf):32-34}）；</li>
 *   <li>项圈层 = {@code dire_wolf/collar}（{@link MiteDireWolfCollarLayer}）；</li>
 *   <li>{@code preRenderScale} 缩放 **1.1×**（{@code RenderDireWolf:18-20}，构造以 {@code par2 * scale} 作影径）。</li>
 * </ul>
 *
 * <p>**登记**：① 现代 {@code WolfArmorLayer}（26.3 特性，R196 无狼铠）保留不动（避免既有渲染回退）；
 * ② R196 {@code looksAngry()} 以现代 {@code WolfRenderState.isAngry} 表达（现代 {@code Wolf.isAngry}）；
 * ③ 影径现代由 {@code getShadowRadius} 给出（0.5 × 1.1 = 0.55）；R196 构造即 {@code par2 * scale}，等价。
 * ④ 贴图**复用 A 窗已拷入的原包字节**（`assets/mite/textures/entity/dire_wolf/*.png`），未自造。
 */
public class MiteDireWolfRenderer extends WolfRenderer {
	/** R196 {@code RenderDireWolf.setTextures():13-15}。 */
	private static final Identifier NEUTRAL = Identifier.fromNamespaceAndPath("mite", "textures/entity/dire_wolf/neutral.png");
	private static final Identifier TAME = Identifier.fromNamespaceAndPath("mite", "textures/entity/dire_wolf/tame.png");
	private static final Identifier ANGRY = Identifier.fromNamespaceAndPath("mite", "textures/entity/dire_wolf/angry.png");
	/** R196 {@code bgl:48 new RenderDireWolf(..., 0.5F, 1.1F)}。 */
	private static final float SCALE = 1.1F;

	public MiteDireWolfRenderer(EntityRendererProvider.Context context) {
		super(context);
		// 换掉现代项圈层（硬编码 minecraft:wolf_collar）与默认层序；狼铠层保留。
		this.layers.clear();
		this.addLayer(new WolfArmorLayer(this, context.getModelSet(), context.getEquipmentRenderer()));
		this.addLayer(new MiteDireWolfCollarLayer(this));
	}

	@Override
	public Identifier getTextureLocation(WolfRenderState state) {
		if (state.collarColor != null) {          // 已驯服（bhy.a(sf): 优先 tame）
			return TAME;
		}

		return state.isAngry ? ANGRY : NEUTRAL;   // 否则发怒 / 平静
	}

	@Override
	protected void scale(WolfRenderState state, PoseStack poseStack) {
		poseStack.scale(SCALE, SCALE, SCALE);     // R196 RenderDireWolf.preRenderScale:18-20
	}
}
