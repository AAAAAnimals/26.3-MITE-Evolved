package com.mite.client;

import com.mite.content.MiteRunegatePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;

/**
 * R196 客户端符文门传送状态机（{@code bcw:1315-1318} 信号 + {@code bdi:80-92} 计数器）——工单 #38。
 *
 * <pre>
 * if (is_runegate_teleporting) {
 *    if (++runegate_counter == 20) send(runegate_execute);
 *    else if (runegate_counter &gt; 20) runegate_counter = 30;
 * } else if (runegate_counter &gt; 0) {
 *    if (runegate_counter == 30) atv.O.g.a();   // bfl.a = 重载渲染区块（端口 → Minecraft.levelExtractor.allChanged()）
 *    runegate_counter--;
 * }
 * </pre>
 */
public final class MiteRunegateClient {
	private MiteRunegateClient() {
	}

	private static boolean teleporting;
	private static int counter;

	/** 服务端信号接收（{@code bcw:1314-1319}）。 */
	public static void applySignal(int signal) {
		switch (signal) {
			case MiteRunegatePayload.START -> {
				// bcw:1314-1316: is_runegate_teleporting = true; runegate_counter = 0;
				teleporting = true;
				counter = 0;
			}
			case MiteRunegatePayload.FINISHED -> {
				// bcw:1317-1319: is_runegate_teleporting = false; runegate_counter = 30;
				teleporting = false;
				counter = 30;
			}
			default -> {
			}
		}
	}

	public static boolean isTeleporting() {
		return teleporting;
	}

	public static int counter() {
		return counter;
	}

	/** 断开/换世界时清本地状态（R196 客户端状态随连接重建）。 */
	public static void clear() {
		teleporting = false;
		counter = 0;
	}

	/** R196 {@code bdi:80-92}（客户端逐 tick）。 */
	public static void tick() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			clear();
			return;
		}
		if (teleporting) {
			if (++counter == 20) {
				ClientPlayNetworking.send(new MiteRunegatePayload(MiteRunegatePayload.EXECUTE));
			} else if (counter > 20) {
				counter = 30;
			}
		} else if (counter > 0) {
			// bdi:87-89（原文）：if (this.runegate_counter == 30 && this == atv.getClientPlayer()) { atv.O.g.a(); }
			//   atv.O.g.a() = bfl.a()：对每个已编译区块调用 c() 释放顶点缓冲（bfl:251），即"重载全部渲染区块"。
			// 现代等价入口（26.3）：Minecraft.levelExtractor.allChanged()（LevelExtractor:531-542）—
			//   clearTintCaches + 重建 SectionUpdateTracker + 置 shouldInvalidateCompiledGeometry，
			//   下一帧 extract 执行 LevelRenderer.invalidateCompiledGeometry(:1175-1211)：releaseAllBuffers、
			//   clearCompileQueue、重建 ViewArea、清空可见段/遮挡图。与 bfl.a() 的"全部区块重建"同义。
			//   直接调 invalidateCompiledGeometry 需自备 Options/Camera/BlockColors 并绕过帧内时序；
			//   allChanged() 是原版在 renderDistance 变化 / setLevel 后重载几何的同一路径（Minecraft:1062）。
			// 跨维度过门本就会换 ClientLevel 自然重建；同维符文门传送（MiteRunegate:99-104 走 teleportTo 不换 Level）
			// 依赖此调用，否则画面不重填充 —— 与 canonical 一致。
			// A-134：canonical bdi:87-89 是 `if (counter == 30 && this == atv.getClientPlayer())`，
			// 只在 counter 恰好 30 的那一 tick 重载一次；早先写在 `counter > 0` 分支里，30→1 每 tick
			// 都 allChanged()（30 次全量几何重建）。
			if (counter == 30) {
				Minecraft.getInstance().levelExtractor.allChanged();
			}
			counter--;
		}
	}
}
