package com.mite.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * R196「按 Z 放大视角」的客户端状态（工单 O-193 · SC-03）。
 *
 * <p><b>canonical 证据（逐行）</b>：
 * <ul>
 *   <li>{@code aul.java:72} —— {@code public ats keyBindZoom = new ats("key.zoom", 44);}（LWJGL 键码 44 = Z）；</li>
 *   <li>{@code aul.java:136-138} —— 该键与 {@code keyBindToggleRun}/{@code keyBindRedrawChunks} 一同被并入
 *       {@code W}（keyBindings）数组末尾 ⇒ 归「移动」类；</li>
 *   <li>{@code atv.java:1579-1581} —— {@code if (this.u.keyBindZoom.c()) { this.h.zoomed = !this.h.zoomed; }}
 *       ⇒ <b>按一次切换</b>（toggle），<b>不是按住</b>；</li>
 *   <li>{@code bdi.java:20} —— {@code public boolean zoomed;}（状态挂在玩家实体上 ⇒ 重连=新实体=自动复位）；</li>
 *   <li>{@code bex.java:214-216}（= {@code EntityPlayerSP.getFOVMultiplier()}）—— {@code if (zoomed) var1 /= 4.0F;}
 *       ⇒ <b>视角放大 = FOV 倍率 ÷4</b>；</li>
 *   <li>{@code bfe.java:740-744} —— 鼠标视角速度因子 {@code var4 /= 4.0F}（`zoom 时灵敏度 ÷4`）；
 *       平滑仍是 vanilla：{@code bfe.java:243-255} {@code S += (U - S) * 0.5F} 且夹在 {@code [0.1F, 1.5F]}。</li>
 * </ul>
 *
 * <p><b>端口映射（26.3）</b>：键码体系已切换为 SDL scancode ⇒ {@link InputConstants#KEY_Z}（=29）；
 * 平滑与夹取在 26.3 由 {@code Camera.tickFov():178-180} 原生保持同式（0.5 夹 0.1..1.5）⇒ <b>无需改</b>；
 * FOV 与灵敏度两处 ÷4 分别见 {@code R196ZoomFovMixin} / {@code R196ZoomMouseMixin}。
 *
 * <p><b>登记（适配）</b>：R196 的 zoom 只影响本地玩家（{@code bex} = EntityPlayerSP）⇒ 两个 mixin 都限定
 * 「本地玩家 + 已缩放」两项条件；R196 无 zoom 的音效/粒子，端口同样不加。
 */
public final class MiteZoom {
	/** R196 {@code key.zoom:44} ⇒ 26.3 scancode {@code InputConstants.KEY_Z}=29；语言键 {@code key.zoom}（O-173 已按 R196 原文补入）。 */
	public static final KeyMapping KEY_ZOOM = new KeyMapping("key.zoom", InputConstants.KEY_Z, KeyMapping.Category.MOVEMENT);

	/** R196 {@code bdi.java:20 zoomed}；单一状态源（客户端）。 */
	private static boolean zoomed;

	private MiteZoom() {
	}

	public static boolean isZoomed() {
		return zoomed;
	}

	/** canonical {@code atv.java:1580}：{@code zoomed = !zoomed}（按一次切换）。 */
	public static void toggle() {
		zoomed = !zoomed;
	}

	public static void init() {
		KeyMappingHelper.registerKeyMapping(KEY_ZOOM);
		// canonical atv.java:1579-1581：在客户端 tick 的按键处理里消费一次点击 ⇒ 切换一次状态。
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (KEY_ZOOM.consumeClick()) {
				toggle();
			}
		});
		// canonical：状态挂在玩家实体上（bdi.java:20）⇒ 断开连接 = 新实体 = zoomed 复位。
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> zoomed = false);
	}
}
