package com.mite.mixin;

import com.mite.content.MiteFrenzied;

import net.minecraft.world.entity.monster.skeleton.Skeleton;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-297（FS-AI-FRZ-01）：{@code frenzied_by_bone_lord_countdown} 的端口承载（canonical {@code tr:7,42-54,107-109}）。
 *
 * <pre>
 * tr:7       private int frenzied_by_bone_lord_countdown;
 * tr:42-50   setFrenziedByBoneLordCountdown(v)：正即狂暴；跨 0 边界同步字节（端口无客户端消费点，登记不实现同步）
 * tr:53-54   isFrenziedByBoneLord()：countdown &gt; 0
 * tr:107-109 c()：每 tick {@code if (countdown &gt; 0) countdown--}
 * </pre>
 *
 * <p>挂在 {@link Skeleton} 上：R196 {@code tr} 家族 = 全部骨骼生物（Longdead / BoneLord / AncientBoneLord），
 * 端口判定同 {@code MiteEntityIdentity.isR196Tr}（{@code entity instanceof Skeleton}）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Skeleton.class)
public abstract class R196FrenziedByBoneLordMixin implements MiteFrenzied {
	@Unique
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> mite$boneLordFrenzy =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Skeleton.class,
					net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
	@Unique
	private int mite$frenziedByBoneLordCountdown;

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineBoneLordFrenzy(net.minecraft.network.syncher.SynchedEntityData.Builder builder, CallbackInfo ci) {
		builder.define(mite$boneLordFrenzy, false);
	}

	@Override
	public boolean mite$isFrenziedByBoneLord() {
		Skeleton self = (Skeleton) (Object) this;
		return self.level().isClientSide() ? self.getEntityData().get(mite$boneLordFrenzy)
				: this.mite$frenziedByBoneLordCountdown > 0;
	}

	@Override
	public void mite$setFrenziedByBoneLordCountdown(int countdown) {
		if ((this.mite$frenziedByBoneLordCountdown > 0) != (countdown > 0)) {
			((Skeleton) (Object) this).getEntityData().set(mite$boneLordFrenzy, countdown > 0);
		}
		this.mite$frenziedByBoneLordCountdown = countdown;
	}

	@Override
	public int mite$getFrenziedByBoneLordCountdown() {
		return this.mite$frenziedByBoneLordCountdown;
	}

	/** canonical {@code tr:107-109}：每 tick 自减。 */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$decrementFrenziedByBoneLord(CallbackInfo ci) {
		if (!((Skeleton) (Object) this).level().isClientSide() && this.mite$frenziedByBoneLordCountdown > 0) {
			this.mite$setFrenziedByBoneLordCountdown(this.mite$frenziedByBoneLordCountdown - 1);
		}
	}
}
