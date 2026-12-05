package com.mite.mixin.client;

import com.mite.client.MiteZoom;

import net.minecraft.client.MouseHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196「按 Z 放大视角」— 鼠标视角速度 ÷4（工单 O-193 · SC-03）。
 *
 * <p>canonical {@code bfe.java:738-744}（鼠标视角更新）：
 * <pre>
 *    float var3 = this.q.u.c * 0.6F + 0.2F;      // 灵敏度曲线
 *    float var4 = var3 * var3 * var3 * 8.0F;
 *    if (this.q.h.zoomed) {
 *       var4 /= 4.0F;                            // zoom 时视角速度 ÷4
 *    }
 * </pre>
 *
 * <p>端口对应（26.3 {@code MouseHandler.turnPlayer(double):319-322}）：
 * <pre>
 *    double ss = this.minecraft.options.sensitivity().get() * 0.6F + 0.2F;   // 同一个曲线
 *    double sensitivityMod = ss * ss * ss;
 *    double sens = sensitivityMod * 8.0;                                     // ← 本 mixin 就在这一处
 *    ...
 *    xo = this.accumulatedDX * sens;  yo = this.accumulatedDY * sens;
 * </pre>
 * 取 {@code sens}（方法内第 3 个 double 局部，ordinal=2）除以 4 —— 与 canonical「因子 ÷4」逐值等价，
 * 且**不改灵敏度设置、不写盘、不碰 smoothCamera/瞄具分支**（R196 无瞄具分支）。
 *
 * <p>范围：仅 zoom 生效（canonical 的 {@code this.q.h} = 本地玩家；现代灵敏度只作用于本地玩家）。
 * <b>待上机确认点</b>：ordinal 依赖 26.3 该方法内 double 局部的声明顺序（ss, sensitivityMod, sens）
 * ⇒ 已由守卫 {@code R196ZoomKeyCheck} 钉住该方法的三行原文；若未来版本漂移，守卫先红。
 */
@Mixin(MouseHandler.class)
public class R196ZoomMouseMixin {
	/** canonical {@code bfe.java:742-744}：{@code var4 /= 4.0F}。 */
	private static final double ZOOM_LOOK_DIVISOR = 4.0D;

	@ModifyVariable(method = "turnPlayer", at = @At("STORE"), ordinal = 2)
	private double mite$zoomMouseSpeed(double sens) {
		return MiteZoom.isZoomed() ? sens / ZOOM_LOOK_DIVISOR : sens;
	}
}
