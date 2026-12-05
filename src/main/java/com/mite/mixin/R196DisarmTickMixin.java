package com.mite.mixin;

import com.mite.content.MiteDisarmState;

import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code og.ticks_disarmed}（缴械后 40 tick 内不能拾取物品）：
 *
 * <pre>
 * uf:1218            entity_living.ticks_disarmed = 40;          // 缴械命中
 * og:613-615         if (this.ticks_disarmed &gt; 0) this.ticks_disarmed--;   // 每 tick 递减（og.c() = mob tick）
 * og:1163-1168 bD()  return this.ticks_disarmed &gt; 0 ? false : this.bs;     // = canPickUpLoot()
 * og:347-349         NBT：> 0 时写 "ticks_disarmed"
 * </pre>
 *
 * <p>26.3 对应点：{@link Mob#canPickUpLoot()}（捡物门）、{@link Mob#tick()}（递减）、
 * {@code addAdditionalSaveData}/{@code readAdditionalSaveData}（持久化）。
 */
@Mixin(Mob.class)
public abstract class R196DisarmTickMixin implements MiteDisarmState {
	@Unique
	private int mite$ticksDisarmed;

	@Override
	public int mite$getTicksDisarmed() {
		return this.mite$ticksDisarmed;
	}

	@Override
	public void mite$setTicksDisarmed(int ticks) {
		this.mite$ticksDisarmed = ticks;
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$decrementDisarmTicks(CallbackInfo ci) {
		if (this.mite$ticksDisarmed > 0) {
			this.mite$ticksDisarmed--; // og:613-615
		}
	}

	@Inject(method = "canPickUpLoot", at = @At("HEAD"), cancellable = true)
	private void mite$disarmedCannotPickUpLoot(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (this.mite$ticksDisarmed > 0) {
			cir.setReturnValue(false); // og:1167
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveDisarmTicks(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
		if (this.mite$ticksDisarmed > 0) {
			output.putInt("ticks_disarmed", this.mite$ticksDisarmed); // og:347-349
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadDisarmTicks(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		this.mite$ticksDisarmed = input.getIntOr("ticks_disarmed", 0);
	}
}
