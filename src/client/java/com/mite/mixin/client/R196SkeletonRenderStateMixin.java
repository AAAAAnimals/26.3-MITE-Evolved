package com.mite.mixin.client;

import com.mite.client.MiteWitherSkeletonState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SkeletonRenderState.class)
public class R196SkeletonRenderStateMixin implements MiteWitherSkeletonState {
	@Unique private boolean mite$witherType;

	@Override public boolean mite$isWitherType() { return this.mite$witherType; }

	@Override public void mite$setWitherType(boolean wither) { this.mite$witherType = wither; }
}