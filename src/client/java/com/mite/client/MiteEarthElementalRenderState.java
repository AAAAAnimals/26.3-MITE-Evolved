package com.mite.client;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/**
 * 土元素/黏土傀儡渲染状态（O-198 批次 C）。
 *
 * <p>canonical {@code RenderEarthElemental.getTextures:45-72} 每帧依 {@code EntityEarthElemental.getType()}
 * 选 {@code textures[0..9]}；26.3 的渲染状态按实体缓存，故把「槽位 + 对应 glow 贴图」带进状态，
 * 供 {@link MiteEarthElementalRenderer} 在 {@code getTextureLocation} / glow 层消费。
 */
public class MiteEarthElementalRenderState extends HumanoidRenderState {
	/** canonical {@code RenderEarthElemental.java:2-11,32-43} 的 0..9 槽位。 */
	public int textureIndex;

	/** canonical {@code textures_glowing[textureIndex]}（{@code bgm.java:26-37}；原包 10 槽均有 glow）。 */
	public Identifier glow;
}
