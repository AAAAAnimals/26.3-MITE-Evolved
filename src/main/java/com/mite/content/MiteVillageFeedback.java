package com.mite.content;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 村庄声望的**玩家可见提示**（O-293 第 2 项）。
 *
 * <p><b>为什么是 HUD（action bar）而不是 GUI</b>：端口**没有任何村庄声望 GUI 载体**（全仓无声望界面/容器；
 * R196 原包也无对应 GUI —— 声望只存在于 {@code rj.j} 这张 TreeMap 里，⟂ 见 {@link MiteVillageRuntime}）。
 * 按派单裁定：**无 GUI 载体 ⇒ 用 HUD 提示代替**。
 *
 * <p><b>阈值只用一处</b>：{@link MiteVillageRuntime#HOSTILE_THRESHOLD}（canonical {@code rj.d(String):311-313}
 * {@code return this.a(name) <= -15;}）——本类不在别处重复写 {@code -15}。
 *
 * <p><b>文案</b>：R196 原包 lang **无**声望相关键（`en_US.lang` 全文检索 `reputation`/`village` 只有
 * `selectWorld.mapFeatures.info` 与实体名）⇒ 新增两个键并于 {@code assets/mite/lang/{en_us,zh_cn}.json} 登记：
 * {@code mite.village.reputation}（普通）与 {@code mite.village.reputation.hostile}（敌对提示）。
 *
 * <p><b>触发</b>：只在声望**发生变化**时由 4 个变更点调用（铁傀儡被打、村民被打、婴儿村民被打、交易完成），
 * 不做每 tick 轮询；批量 +5（{@code addReputationToAll}）不逐人通知（登记）。
 */
public final class MiteVillageFeedback {
	private MiteVillageFeedback() {
	}

	/** 声望变化后给该名字的在线玩家发一条 action bar 提示（值含负号）。 */
	public static void notifyReputation(ServerLevel level, String name, int value) {
		if (level.getServer() == null) {
			return;
		}

		ServerPlayer player = level.getServer().getPlayerList().getPlayerByName(name);

		if (player == null) {
			return;
		}

		boolean hostile = value <= MiteVillageRuntime.HOSTILE_THRESHOLD;   // canonical rj.d(String):311-313
		Component message = Component.translatable(
				hostile ? "mite.village.reputation.hostile" : "mite.village.reputation", value);

		player.sendOverlayMessage(message);   // 现代 action bar（26.3 ServerPlayer:1846-1848）
	}
}
