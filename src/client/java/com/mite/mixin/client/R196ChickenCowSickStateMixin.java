package com.mite.mixin.client;

import com.mite.client.MiteSickRenderState;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({ChickenRenderState.class, CowRenderState.class})
public class R196ChickenCowSickStateMixin implements MiteSickRenderState {
	@Unique private boolean mite$sick;

	@Override public boolean mite$isSick() { return this.mite$sick; }
	@Override public void mite$setSick(boolean sick) { this.mite$sick = sick; }
}
