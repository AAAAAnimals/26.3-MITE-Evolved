package com.mite.client;

import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * R196 亡魂贴图接线（工单 O-196 · #15 批次 A）。
 *
 * <p><b>canonical 证据</b>：R196 亡魂走 {@code bhz}（僵尸渲染族，{@code bgl.java:54}），贴图槽 {@code bhz.java:22-25}：
 * {@code zombie} / {@code zombie_villager} / {@code zombie_pigman} / {@code zombie/revenant}；
 * 选择式 {@code bhz.java:41}（{@code isRevenant() ? 3 : (bT() ? 1 : 0)}）。
 * 自发光：原包含 {@code zombie/revenant_glow.png}（{@code bgm.java:29-38}）⇒ 以 {@code EyesLayer} 复刻。
 * **模型族相同**（{@code bhz} 用僵尸模型）⇒ 本类只换**贴图**与自发光层。
 */
public class MiteRevenantRenderer extends ZombieRenderer {
	public MiteRevenantRenderer(EntityRendererProvider.Context context, Identifier texture, Identifier glow) {
		super(context);
		this.texture = texture;
		this.addLayer(new EyesLayer<ZombieRenderState, ZombieModel<ZombieRenderState>>(this) {
			@Override
			public RenderType renderType() {
				return RenderTypes.eyes(glow);
			}
		});
	}

	private final Identifier texture;

	@Override
	public Identifier getTextureLocation(ZombieRenderState state) {
		return this.texture;
	}
}
