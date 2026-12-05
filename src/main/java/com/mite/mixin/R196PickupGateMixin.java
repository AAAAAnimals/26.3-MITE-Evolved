package com.mite.mixin;

import com.mite.content.MitePickupGate;

import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * O-306（FS-BUCKET-01）：{@code prevent_item_pickup_due_to_held_item_breaking_until} 的端口字段
 * （canonical {@code jv} 的同名字段，毫秒时间戳）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(ServerPlayer.class)
public abstract class R196PickupGateMixin implements MitePickupGate {
	@Unique
	private long mite$pickupBlockedUntil;

	@Override
	public void mite$setPickupBlockedUntil(long epochMillis) {
		this.mite$pickupBlockedUntil = epochMillis;
	}

	@Override
	public long mite$getPickupBlockedUntil() {
		return this.mite$pickupBlockedUntil;
	}
}
