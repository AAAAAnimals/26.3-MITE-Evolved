package com.mite.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SilverfishRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/**
 * R196 蠹虫族贴图接线（工单 O-196 · #15 批次 A）。
 *
 * <p><b>canonical 证据</b>：R196 三只 MITE 蠹虫共用 {@code bhl}（{@code bgl.java:65,66,67}），贴图槽
 * {@code bhl.java:13-16}：{@code silverfish} / {@code netherspawn} / {@code copperspine} / {@code hoary}；
 * 选择式 {@code bhl.java:31-34}（{@code isNetherspawn() ? 1 : (isCopperspine() ? 2 : (isHoarySilverfish() ? 3 : 0))}）。
 * **模型族相同**（{@code bhl} 用蠹虫模型）⇒ 本类只换**贴图**。
 */
public class MiteSilverfishRenderer extends SilverfishRenderer {
	public MiteSilverfishRenderer(EntityRendererProvider.Context context, Identifier texture) {
		super(context);
		this.texture = texture;
	}

	private final Identifier texture;

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return this.texture;
	}
}
