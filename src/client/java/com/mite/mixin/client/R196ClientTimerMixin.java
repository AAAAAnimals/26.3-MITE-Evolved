package com.mite.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 客户端计时器（{@code aur.java:19-60}，{@code new aur(20)} 见 {@code atv:60}）。
 *
 * <p>canonical 每帧算术（{@code a()}）：
 * <ul>
 *   <li>{@code var3 = now - g}（本帧毫秒差）；{@code 0 <= var3 <= 1000} 才累计到观测率窗口 {@code i}，
 *       超过 1000ms 或为负时**丢弃该段**：{@code f = now/1000}（{@code aur.java:24,37-39}）。</li>
 *   <li>观测率平滑：{@code i > 1000} 时 {@code j += (i/(now-h) - j) * 0.2F}（{@code :26-32}）。</li>
 *   <li>{@code var13 = (now/1000 - f) * j}，**钳到 [0,1] 秒**（{@code :42-50}）。</li>
 *   <li>{@code e += var13 * d * a}（{@code d = 1.0F} 常量、{@code a = 20}），
 *       {@code b = (int)e}、{@code e -= b}、{@code b > 10 → b = 10}、{@code c = e}（{@code :52-59}）。</li>
 * </ul>
 *
 * <p>现代 {@code DeltaTracker.Timer.advanceGameTime}（{@code reference/mc-26.3-src/net/minecraft/client/DeltaTracker.java:56-63}）
 * 只做 {@code residual += deltaTicks} 后取整，**没有每帧 1 秒钳制**，长卡顿后由调用方
 * {@code Math.min(10, ticksToDo)} 追帧 ⇒ 与 canonical「丢段不追」不同。本 mixin 在 HEAD 整体替换为该算术。
 *
 * <p>两时钟分别采样：宿主 currentMs 承接平台毫秒钟；独立 System.nanoTime()/1000000L 承接 h/f。
 * R196 第一钟为 LWJGL2 Sys.getTime()*1000/Sys.getTimerResolution()，其底层生产者与宿主 Util 时钟的
 * 完整等价证据仍待补，不能因两钟同帧接近就声明相等。固定20tps来自唯一 canonical new aur(20)。
 */
@Mixin(targets = "net.minecraft.client.DeltaTracker$Timer")
public class R196ClientTimerMixin {
	/** canonical {@code a}（ticks per second）。 */
	@Unique
	private static final float mite$ticksPerSecond = 20.0F;

	/** canonical {@code g}：上一帧的毫秒时间戳（构造时初始化，与 {@code lastMs} 同义）。 */
	@Shadow
	private long lastMs;

	/** Modern render consumers read the current frame's game-time increment here. */
	@Shadow
	private float deltaTicks;

	/** canonical {@code c}: render interpolation; vanilla keeps its own paused snapshot. */
	@Shadow
	private float deltaTickResidual;

	/** canonical {@code f}：上一帧的秒时间戳（构造时 0.0，见 {@code aur.java:3}）。 */
	@Unique
	private double mite$lastSeconds;

	/** canonical {@code i}：观测率窗口累计毫秒。 */
	@Unique
	private long mite$rateAccumMs;

	/** canonical {@code h}：观测率窗口起点毫秒。 */
	@Unique
	private long mite$rateLastMs;

	/** canonical {@code j}：观测速率（初值 1.0）。 */
	@Unique
	private double mite$observedRate = 1.0D;

	/** canonical {@code e}：tick 余量。 */
	@Unique
	private float mite$residual;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$initializeSecondClock(float ticksPerSecond, long currentMs,
			it.unimi.dsi.fastutil.floats.FloatUnaryOperator targetMsptProvider,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		this.mite$rateLastMs = System.nanoTime() / 1000000L;
	}

	@Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
	private void mite$r196AdvanceGameTime(long currentMs, CallbackInfoReturnable<Integer> ci) {
		long deltaMs = currentMs - this.lastMs;
		long independentMs = System.nanoTime() / 1000000L;
		double nowSeconds = independentMs / 1000.0D;
		if (deltaMs <= 1000L && deltaMs >= 0L) {
			this.mite$rateAccumMs += deltaMs;
			if (this.mite$rateAccumMs > 1000L) {
				long span = independentMs - this.mite$rateLastMs;
				double observed = (double) this.mite$rateAccumMs / span;
				this.mite$observedRate = this.mite$observedRate
						+ (observed - this.mite$observedRate) * 0.2F;
				this.mite$rateLastMs = independentMs;
				this.mite$rateAccumMs = 0L;
			}
			if (this.mite$rateAccumMs < 0L) this.mite$rateLastMs = independentMs;
		} else {
			this.mite$lastSeconds = nowSeconds;
		}
		this.lastMs = currentMs;
		double deltaSeconds = (nowSeconds - this.mite$lastSeconds) * this.mite$observedRate;
		this.mite$lastSeconds = nowSeconds;
		if (deltaSeconds < 0.0D) deltaSeconds = 0.0D;
		if (deltaSeconds > 1.0D) deltaSeconds = 1.0D;
		this.deltaTicks = (float) (deltaSeconds * 1.0F * mite$ticksPerSecond);
		// aur:52 narrows once, after adding the previous float residual to the double product.
		this.mite$residual = (float) (this.mite$residual + deltaSeconds * 1.0F * mite$ticksPerSecond);
		int ticks = (int) this.mite$residual;
		this.mite$residual = this.mite$residual - ticks;
		if (ticks > 10) ticks = 10;
		this.deltaTickResidual = this.mite$residual;
		ci.setReturnValue(ticks);
	}
}
