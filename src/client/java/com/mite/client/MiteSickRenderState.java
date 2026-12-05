package com.mite.client;

/**
 * R196 病畜外观通道：{@code bhi.java:3,28-30}（猪）与 {@code bhk.java:6,34-36}（羊）
 * 在 {@code !isWell()} 时换病态贴图（{@code textures/entity/pig/sick}、{@code .../sheep/sick}）。
 * 现代渲染器把实体与渲染态拆开（{@code PigRenderer.getTextureLocation(PigRenderState)}），
 * 故用渲染态上的鸭子接口承载该布尔。
 */
public interface MiteSickRenderState {
	boolean mite$isSick();

	void mite$setSick(boolean sick);
}