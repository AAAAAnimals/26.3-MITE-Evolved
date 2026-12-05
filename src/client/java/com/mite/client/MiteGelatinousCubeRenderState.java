package com.mite.client;

import net.minecraft.client.renderer.entity.state.SlimeRenderState;

/**
 * 凝胶立方体族渲染状态（O-202 · UV-163-R6）。
 *
 * <p>canonical {@code RenderGelatinousCube.getTextures:54-58} 依实体身份选 0..4 槽；26.3 渲染状态按实体
 * 缓存，故把槽位放进状态（{@code size}/{@code squish} 继续由 {@link SlimeRenderState} 承载，
 * 与 {@code AbstractCubeMobRenderer.extractRenderState} 的 canonical 挤压值同源）。
 */
public class MiteGelatinousCubeRenderState extends SlimeRenderState {
	/** canonical {@code RenderGelatinousCube.java:4-8} 的贴图槽（0 slime / 1 jelly / 2 blob / 3 ooze / 4 pudding）。 */
	public int textureIndex;
}
