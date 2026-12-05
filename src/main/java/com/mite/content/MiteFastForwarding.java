package com.mite.content;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerLevel;

/**
 * R196 {@code js.fast_forwarding}（{@code js:39} 字段；{@code js:904/929} 置位/复位）——工单 #48。
 *
 * <p>回补期间为 true，供随机消费者分支：
 * <ul>
 *   <li>{@code arm:221}（藤蔓蔓延）{@code fast_forwarding ? chance_in_16 : chance_in_4}；</li>
 *   <li>{@code aoz:177}（树叶风落）{@code !fast_forwarding || chance_in_32}；</li>
 *   <li>{@code aoz:175} 的 {@code + total_time} 与 {@code arm:294} 的坐标哈希不受影响。</li>
 * </ul>
 *
 * <p><b>现状</b>：置位点（#48 回补执行体 {@code tickBlocksInFastForward}）尚未接线 ⇒ 恒 false，
 * 与 R196「非回补期」行为一致（消费者不消费 {@code chance_in_32}/{@code chance_in_16}）。
 * 执行体落地后只需在进入/退出回补时调用 {@link #setFastForwarding}。
 *
 * <p><b>登记（适配）</b>：R196 的 {@code fast_forwarding} 在 {@code js}（主世界世界服务器）上；
 * 端口按 {@link ServerLevel}（维度）分别记录（每维度一个回补标志），语义等价于「该世界正在回补」。
 */
public final class MiteFastForwarding {
	private static final Map<ServerLevel, Boolean> FLAGS = new WeakHashMap<>();

	private MiteFastForwarding() {
	}

	public static boolean isFastForwarding(ServerLevel level) {
		return Boolean.TRUE.equals(FLAGS.get(level));
	}

	public static void setFastForwarding(ServerLevel level, boolean value) {
		if (value) {
			FLAGS.put(level, Boolean.TRUE);
		} else {
			FLAGS.remove(level);
		}
	}
}
