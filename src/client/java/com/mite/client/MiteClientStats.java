package com.mite.client;

import com.mite.content.MiteStatsPayload;
import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodStats;
import com.mite.player.MitePlayerData;

import net.minecraft.world.entity.player.Player;

/**
 * 客户端保存服务端同步来的 MITE 生存状态（F08）。
 *
 * <p>C10：服务端权威状态不仅用于 HUD，还要写回本地玩家的 {@link MiteFoodData} /
 * {@link MitePlayerData}，否则本地 {@code ConsumableMixin.canConsume} 会读到客户端默认的
 * 6/6、蛋白/植物营养素为 0，导致进食动画/预测与服务端裁决不一致。
 */
public final class MiteClientStats {
	private MiteClientStats() {
	}

	private static volatile MiteStatsPayload latest;
	private static volatile Integer latestMalnourishedBits;

	public static void set(MiteStatsPayload payload) {
		latest = payload;
	}

	public static void clear() {
		latest = null;
		latestMalnourishedBits = null;
	}

	public static MiteStatsPayload get() {
		MiteStatsPayload payload = latest;
		Integer bits = latestMalnourishedBits;
		if (payload == null || bits == null) return payload;
		return new MiteStatsPayload(payload.satiation(), payload.nutrition(), payload.hunger(),
				payload.protein(), payload.essentialFats(), payload.phytonutrients(), bits >> 8,
				(bits & 5) != 0, payload.skills(), payload.visionDimming(), payload.nutritionLimit());
	}

	/** Called on the client thread; bcw assigns flags, value, then the transmitted level. */
	public static void applyMalnourished(int bits, Player player) {
		latestMalnourishedBits = bits;
		if (player instanceof MitePlayerData data) data.mite$applyMalnourishedSync(bits);
	}

	/**
	 * 把最新服务端快照写入本地玩家数据（仅在客户端主线程调用）。
	 *
	 * <p>{@code MiteStatsSync} 已在登录/重生/维度切换强制全量发送，并在数值变化时增量发送，
	 * 因此这里逐字段覆盖即可让客户端进食预测使用与服务端相同的数值；最终裁决仍在服务端。
	 */
	public static void applyTo(Player player) {
		MiteStatsPayload payload = latest;

		if (payload == null || player == null) {
			return;
		}

		if (player.getFoodData() instanceof MiteFoodData foodData) {
			MiteFoodStats stats = foodData.mite$stats();
			stats.setSyncedNutritionLimit(payload.nutritionLimit());
			// checkLimit=false：快照本身已按服务端上限裁剪，这里不能再按客户端等级二次裁剪。
			stats.setSatiation(payload.satiation(), false, null);
			stats.setNutrition(payload.nutrition(), false, null);
			stats.setHunger(payload.hunger());
		}

		if (player instanceof MitePlayerData data) {
			data.mite$setProtein(payload.protein());
			data.mite$setEssentialFats(payload.essentialFats());
			data.mite$setPhytonutrients(payload.phytonutrients());
			data.mite$setInsulinResistance(payload.insulin());
			// R196 bcw:1477 skillset → 客户端 player.setSkills(...)。
			data.mite$setSkills(payload.skills());
			// R196 bcw:826 Packet8UpdateHealth.vision_dimming → 客户端 vision_dimming。
			data.mite$setVisionDimming(payload.visionDimming());
			// An older HUD snapshot must not recompute the level after the newer packed signal.
			Integer bits = latestMalnourishedBits;
			if (bits != null) data.mite$applyMalnourishedSync(bits);
		}
	}
}
