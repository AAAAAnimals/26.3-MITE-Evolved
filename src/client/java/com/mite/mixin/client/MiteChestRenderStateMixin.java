package com.mite.mixin.client;

import com.mite.client.MiteChestMetal;

import net.minecraft.client.renderer.blockentity.state.ChestRenderState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** 给 {@code ChestRenderState} 增加「金属」槽（见 {@link MiteChestMetal}）。 */
@Mixin(ChestRenderState.class)
public class MiteChestRenderStateMixin implements MiteChestMetal {
	@Unique
	private String mite$metal;

	@Override
	public String mite$metal() {
		return this.mite$metal;
	}

	@Override
	public void mite$setMetal(String metal) {
		this.mite$metal = metal;
	}
}
