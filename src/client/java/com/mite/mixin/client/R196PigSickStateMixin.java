package com.mite.mixin.client;

import com.mite.client.MiteSickRenderState;
import net.minecraft.client.renderer.entity.state.PigRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PigRenderState.class)
public class R196PigSickStateMixin implements MiteSickRenderState {
	@Unique
	private boolean mite$sick;

	@Override
	public boolean mite$isSick() {
		return this.mite$sick;
	}

	@Override
	public void mite$setSick(boolean sick) {
		this.mite$sick = sick;
	}
}