package com.mite.mixin;

import com.mite.content.MiteWaterfall;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R80.5：瀑布中冲刺游泳（现代特性）不允许靠抬头获得上浮。
 *
 * <p>MITE 没有现代的「冲刺游泳按视线上浮」路径（{@code Player.travel} 的 isSwimming 分支）；
 * 为忠实还原「不可沿瀑布游上去」，在瀑布里把本次 travel 的净上浮量乘 0.4375，
 * 与 {@link LivingEntityWaterfallMixin} 的固定上浮压制一致（{@code of.java:2129}）。
 */
@Mixin(Player.class)
public class PlayerWaterfallSwimMixin {
	private static final double MITE_WATERFALL_SWIM_MODIFIER = 0.4375;

	@Unique
	private double mite$preTravelY;

	@Unique
	private boolean mite$waterfallSwim;

	@Inject(method = "travel", at = @At("HEAD"))
	private void mite$captureWaterfallSwim(Vec3 input, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		this.mite$waterfallSwim = self.isSwimming() && MiteWaterfall.isInWaterfall(self);
		this.mite$preTravelY = self.getDeltaMovement().y;
	}

	@Inject(method = "travel", at = @At("TAIL"))
	private void mite$dampenWaterfallSwim(Vec3 input, CallbackInfo ci) {
		if (!this.mite$waterfallSwim) {
			return;
		}

		Player self = (Player) (Object) this;
		double newY = self.getDeltaMovement().y;

		if (newY > this.mite$preTravelY) {
			double damped = this.mite$preTravelY + (newY - this.mite$preTravelY) * MITE_WATERFALL_SWIM_MODIFIER;
			self.setDeltaMovement(self.getDeltaMovement().x, damped, self.getDeltaMovement().z);
		}
	}
}
