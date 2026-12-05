package com.mite.mixin;

import com.mite.content.MiteRaycastSeedOffsetHolder;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * 工单 #40：R196 {@code nn.raycast_seed_offset}（{@code nn.java:91}，默认 0、**每实体**）——
 * 供 {@code Raycast.isFullyImpeded} 的 policy 11/15 随机终止使用
 * （{@code ++originator.raycast_seed_offset + originator.k & 32767}）。
 */
@Mixin(Entity.class)
public abstract class MiteRaycastSeedOffsetMixin implements MiteRaycastSeedOffsetHolder {
	@Unique
	private int mite$raycastSeedOffset;

	@Override
	public int mite$incrementRaycastSeedOffset() {
		return ++this.mite$raycastSeedOffset;
	}
}
