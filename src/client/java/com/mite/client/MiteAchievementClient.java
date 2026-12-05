package com.mite.client;

import com.mite.content.MiteAchievement;
import com.mite.content.MiteWorldAchievementPayload;

import net.minecraft.world.item.ItemStack;

/**
 * R196 客户端成就解锁消费（canonical {@code bcw:1277-1287} + {@code awp} 滑入通知）——工单 #38。
 *
 * <ul>
 *   <li>{@code Packet93WorldAchievement}（{@code bcw:743-745} → {@code WorldInfoShared.unlockAchievement}）：
 *       世界成就记录（本类仅留存最近一次，供 HUD/后续 GUI）。</li>
 *   <li>{@code EnumSignal.achievement_unlocked}（{@code bcw:1277-1287}）：{@code la.getStat(id)} → 若为成就
 *       {@code Minecraft.q.a((ko)stat)} = {@code awp.a(ko)}（{@code awp:20-27}）：首行 {@code achievement.get}、
 *       次行成就标题、起点 {@code atv.F()}（当前毫秒）、显示 3000ms、{@code open_inventory_suppressed_countdown = 60}。</li>
 * </ul>
 */
public final class MiteAchievementClient {
	private MiteAchievementClient() {
	}

	private static MiteWorldAchievementPayload lastUnlocked;

	/** R196 {@code WorldInfoShared.achievements} 的客户端镜像（登录全量同步 + 实时广播，按 statId）。 */
	private static final java.util.Map<Integer, MiteWorldAchievementPayload> WORLD_ACHIEVEMENTS =
			new java.util.HashMap<>();

	/** R196 {@code awp} 的字段：{@code e}/{@code f}/{@code h}/{@code j}/{@code g}。 */
	private static String noticeLine1;
	private static String noticeLine2;
	private static ItemStack noticeIcon = ItemStack.EMPTY;
	private static long noticeStartMs;
	private static boolean noticeChallenge;

	/** R196 {@code bex.open_inventory_suppressed_countdown}（{@code bex:60-70}）。 */
	private static int suppressionCountdown;

	/** 本玩家已解锁：仅 Packet91 personal-stat 更新；通知/世界首解广播不写本表。 */
	private static final java.util.Set<Integer> MY_UNLOCKED = new java.util.HashSet<>();

	public static void onUnlocked(MiteWorldAchievementPayload payload) {
		lastUnlocked = payload;
		WORLD_ACHIEVEMENTS.put(payload.statId(), payload);
	}

	public static MiteWorldAchievementPayload lastUnlocked() {
		return lastUnlocked;
	}

	/** R196 {@code WorldInfoShared.getWorldAchievement(ko)}（客户端镜像）。 */
	public static MiteWorldAchievementPayload worldAchievement(int statId) {
		return WORLD_ACHIEVEMENTS.get(statId);
	}

	/** R196 {@code WorldInfoShared.hasAchievementUnlocked(ko)}（= view_mode 1「本世界」）。 */
	public static boolean hasWorldAchievementUnlocked(int statId) {
		return WORLD_ACHIEVEMENTS.containsKey(statId);
	}

	/** R196 PlayerStatsHelper: personal stat table, independent of world-first owner. */
	public static boolean hasPlayerAchievementUnlocked(int statId, String localUsername) {
		return MY_UNLOCKED.contains(statId);
	}

	/** R196 {@code WorldInfoShared.haveAchievementsBeenUnlockedByOtherPlayers}（控制 view_mode 按钮可用性）。 */
	public static boolean haveAchievementsBeenUnlockedByOtherPlayers(String localUsername) {
		for (MiteWorldAchievementPayload payload : WORLD_ACHIEVEMENTS.values()) {
			if (!payload.username().equals(localUsername)) {
				return true;
			}
		}

		return false;
	}

	/** R196 {@code awp.a(ko)}（{@code bcw:1283}）。 */
	public static void onAchievementUnlocked(int statId) {
		onAchievementUnlocked(statId, true);
	}

	public static void onAchievementUnlocked(int statId, boolean notify) {
		// Packet91 到达即写本玩家个人统计表（R196 la 的 stat 表由包处理器无条件更新），与是否弹通知无关。
		MY_UNLOCKED.add(statId);

		if (!notify) {
			return;
		}

		MiteAchievement achievement = MiteAchievement.byStatId(statId);

		if (achievement == null) {
			return;
		}

		noticeLine1 = MiteAchievementIcons.getText();
		noticeLine2 = MiteAchievementIcons.title(achievement.name());
		noticeIcon = MiteAchievementIcons.icon(achievement.name());
		noticeStartMs = System.currentTimeMillis(); // R196 atv.F()
		noticeChallenge = false;
		suppressionCountdown = 60; // R196 awp:26
	}

	/**
	 * R196 {@code bex:60-70}（客户端逐 tick）：背包界面抑制期内不提示；否则若 {@code kp.f}(openInventory)
	 * 尚未解锁，则显示「挑战提示」变体 {@code awp.b(ko)}（{@code awp:29-35}：起点 {@code now-2500}、只画描述）。
	 */
	public static void tick() {
		if (suppressionCountdown == 0 && !MY_UNLOCKED.contains(MiteAchievement.OPEN_INVENTORY_STAT_ID)) {
			// canonical bex:64-65：countdown==0 且个人统计未解锁 ⇒ 调用 awp.b(ko) 只重挂挑战提示（不改个人解锁表）。
			showChallenge(MiteAchievement.byStatId(MiteAchievement.OPEN_INVENTORY_STAT_ID));
		}

		if (suppressionCountdown > 0) {
			suppressionCountdown--;
		}
	}

	private static void showChallenge(MiteAchievement achievement) {
		if (achievement == null) {
			return;
		}

		// canonical awp:29-35 的 b(ko) 只改显示字段、不解锁；解锁由服务端在真正达成时下发。
		// 若此处写表，bex:64 的「背包未解锁 ⇒ 每 tick 重挂挑战提示」会永久失效。
		noticeLine1 = MiteAchievementIcons.title(achievement.name());
		noticeLine2 = MiteAchievementIcons.description(achievement.name());
		noticeIcon = MiteAchievementIcons.icon(achievement.name());
		noticeStartMs = System.currentTimeMillis() - 2500L;
		noticeChallenge = true;
	}

	public static String noticeLine1() {
		return noticeLine1;
	}

	public static String noticeLine2() {
		return noticeLine2;
	}

	public static ItemStack noticeIcon() {
		return noticeIcon;
	}

	public static long noticeStartMs() {
		return noticeStartMs;
	}

	/** R196 {@code awp.j}（{@code awp:29-35}：challenge 变体只画描述、起点 {@code now-2500}）。 */
	public static boolean noticeChallenge() {
		return noticeChallenge;
	}

	/** R196 {@code awp.a():101-103} 的 {@code this.h = 0L}（通知结束）。 */
	public static void clearNotice() {
		noticeStartMs = 0L;
		noticeLine1 = null;
		noticeLine2 = null;
		noticeIcon = ItemStack.EMPTY;
		noticeChallenge = false;
	}

	/** 换世界/断线时清全部本地状态。 */
	public static void clear() {
		clearNotice();
		lastUnlocked = null;
		MY_UNLOCKED.clear();
		WORLD_ACHIEVEMENTS.clear();
		suppressionCountdown = 0;
	}
}
