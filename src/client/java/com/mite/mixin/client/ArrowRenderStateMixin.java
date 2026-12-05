package com.mite.mixin.client;

import com.mite.client.MiteArrowTexture;

import net.minecraft.client.renderer.entity.state.ArrowRenderState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** 给现代 {@code ArrowRenderState} 增加 R196 箭材质名槽（见 {@link MiteArrowTexture}）。 */
@Mixin(ArrowRenderState.class)
public class ArrowRenderStateMixin implements MiteArrowTexture {
	@Unique
	private String mite$arrowMaterial;

	@Override
	public String mite$arrowMaterial() {
		return this.mite$arrowMaterial;
	}

	@Override
	public void mite$setArrowMaterial(String material) {
		this.mite$arrowMaterial = material;
	}
}
