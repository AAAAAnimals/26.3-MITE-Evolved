package com.mite.client;

/**
 * 渲染态侧信道（工单：#C 21:4x §2 金属强箱）：把「该强箱是哪种金属」带进
 * {@code ChestRenderer.submit}（{@code ChestRenderState} 本身只有 {@code material}/{@code type}，
 * 无方块身份）。
 *
 * <p>手法同既有 {@code ArrowRenderStateMixin} + {@link MiteArrowTexture}：对渲染态类加接口 mixin。
 */
public interface MiteChestMetal {
	/** 金属名（{@code iron}/{@code mithril}/…）；非 MITE 强箱时为 {@code null}。 */
	String mite$metal();

	void mite$setMetal(String metal);
}
