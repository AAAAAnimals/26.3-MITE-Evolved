package com.mite.mixin.client;

import com.mite.client.MiteSickRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SheepRenderState.class)
public class R196SheepSickStateMixin implements MiteSickRenderState {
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