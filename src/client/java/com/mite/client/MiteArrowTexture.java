package com.mite.client;

/**
 * 客户端箭渲染状态扩展：携带该箭物品的 R196 材质名，供 {@code TippableArrowRenderer} 选择
 * {@code mite:textures/entity/arrows/<material>.png}（canonical {@code ItemArrow} 10 材质的实体贴图）。
 * 由 {@code com.mite.mixin.client.ArrowRenderStateMixin} 实现。
 */
public interface MiteArrowTexture {
	String mite$arrowMaterial();

	void mite$setArrowMaterial(String material);
}
