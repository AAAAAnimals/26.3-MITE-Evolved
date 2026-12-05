package com.mite.content;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodStats;
import com.mite.player.MitePlayerData;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 把服务端权威的 MITE 生存状态同步给客户端（F08）。
 *
 * <p>按玩家记录上次发送的快照，仅在变化时发送；登录时强制全量发送，
 * 断线时清理，避免 HUD 显示客户端默认值或陈旧值。
 */
public final class MiteStatsSync {
	// jv.onUpdate:606每tick同步营养不良/胰岛素；有变化时不可额外滞后5tick。
	private static final int MIN_INTERVAL_TICKS = 1;
	private static final Map<UUID, MiteStatsPayload> LAST_SENT = new HashMap<>();
	private static final Map<UUID, Long> LAST_SENT_TICK = new HashMap<>();

	private MiteStatsSync() {
	}

	/** Independent unconditional Packet85 stream; the changed HUD snapshot retains its own gate. */
	public static void sendMalnourished(ServerPlayer player) {
		if (!(player instanceof MitePlayerData data)) return;
		int bits = (data.mite$getProtein() == 0 ? 1 : 0)
				| (data.mite$getPhytonutrients() == 0 ? 4 : 0)
				| data.mite$getInsulinResistanceLevelForTransmission() << 3
				| data.mite$getInsulinResistance() << 8;
		ServerPlayNetworking.send(player, new MiteMalnourishedPayload(bits));
	}

	public static void sendIfChanged(ServerPlayer player) {
		long now = player.level().getGameTime();
		Long last = LAST_SENT_TICK.get(player.getUUID());

		if (last != null && now >= last && now - last < MIN_INTERVAL_TICKS) {
			return;
		}

		MiteStatsPayload payload = snapshot(player);

		if (payload == null || payload.equals(LAST_SENT.get(player.getUUID()))) {
			return;
		}

		LAST_SENT.put(player.getUUID(), payload);
		LAST_SENT_TICK.put(player.getUUID(), now);
		ServerPlayNetworking.send(player, payload);
	}

	/** 登录/重生/维度切换时强制全量发送。 */
	public static void send(ServerPlayer player) {
		MiteStatsPayload payload = snapshot(player);

		if (payload != null) {
			LAST_SENT.put(player.getUUID(), payload);
			LAST_SENT_TICK.put(player.getUUID(), player.level().getGameTime());
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void clear(UUID uuid) {
		LAST_SENT.remove(uuid);
		LAST_SENT_TICK.remove(uuid);
	}

	private static MiteStatsPayload snapshot(ServerPlayer player) {
		if (!(player instanceof MitePlayerData data) || !(player.getFoodData() instanceof MiteFoodData foodData)) {
			return null;
		}

		MiteFoodStats stats = foodData.mite$stats();
		return new MiteStatsPayload(stats.satiation(), stats.nutrition(), stats.hunger(),
				data.mite$getProtein(), data.mite$getEssentialFats(), data.mite$getPhytonutrients(),
				data.mite$getInsulinResistance(), data.mite$isMalnourished(), data.mite$getSkills(),
				data.mite$getVisionDimming(), MiteFoodStats.nutritionLimitFor(player.experienceLevel));
	}
}
