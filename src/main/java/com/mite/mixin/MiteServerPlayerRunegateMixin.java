package com.mite.mixin;

import com.mite.content.MiteRunegateHolder;

import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * R196 服务端符文门传送状态（{@code uf:44/49/50}）——工单 #38。
 *
 * <p>{@code uf:49 is_runegate_teleporting} / {@code uf:44 runegate_destination_coords} /
 * {@code uf:50 prevent_runegate_achievement}；驱动链见 {@link com.mite.content.MiteRunegate}。
 */
@Mixin(ServerPlayer.class)
public abstract class MiteServerPlayerRunegateMixin implements MiteRunegateHolder {
	@Unique
	private boolean mite$runegateTeleporting;

	@Unique
	private int[] mite$runegateDestination;

	@Unique
	private boolean mite$preventRunegateAchievement;

	@Override
	public boolean mite$isRunegateTeleporting() {
		return this.mite$runegateTeleporting;
	}

	@Override
	public void mite$setRunegateTeleporting(boolean value) {
		this.mite$runegateTeleporting = value;
	}

	@Override
	public int[] mite$getRunegateDestination() {
		return this.mite$runegateDestination;
	}

	@Override
	public void mite$setRunegateDestination(int[] coords) {
		this.mite$runegateDestination = coords;
	}

	@Override
	public boolean mite$isPreventRunegateAchievement() {
		return this.mite$preventRunegateAchievement;
	}

	@Override
	public void mite$setPreventRunegateAchievement(boolean value) {
		this.mite$preventRunegateAchievement = value;
	}
}
