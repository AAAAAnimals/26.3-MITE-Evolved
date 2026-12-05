package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * S1-066 主线01：**世界级信息**持久字段（canonical {@code WorldInfoShared.village_conditions}，byte）。
 *
 * <p>用于村庄候选门 {@code aiw:39-46}：{@code getDayOfWorld()>=60 && getVillageConditions()>=16}。
 * 新世界默认 0；R196 由 {@code als.fullfillVillageCondition(bit)}（{@code ss:575-587}/{@code wd:65}，位掩码）置位。
 *
 * <p>{@code MiteAchievementGrant.onCraft} 在 {@code wd:62-66} 工具分支写入解锁位 16。
 * 同类 {@code onPickup} 写入作物拾取低位。
 *
 * <p><b>A02 修复（广播 + 登录 + 重同步）</b>：按 canonical {@code als.fullfillVillageCondition:271-273}
 * 在置位后向**当前维度全体玩家**广播 {@link MiteVillageConditionPayload}（{@code ef(7,byte)}）；登录
 * （{@code hn:66-84}/{@code bcw:159}）与重生/维度切换重同步（{@code jv.syncClientPlayer:1473}）另发权威值。
 * 仍未游戏验证。
 */
public final class MiteWorldInfoData extends SavedData {
	/** canonical {@code WorldInfoShared.village_conditions} 为 byte 位掩码。 */
	public static final Codec<MiteWorldInfoData> CODEC = Codec.INT.xmap(
			MiteWorldInfoData::new,
			data -> (int) data.villageConditions);

	public static final SavedDataType<MiteWorldInfoData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "world_info"),
			MiteWorldInfoData::new,
			CODEC,
			DataFixTypes.LEVEL);

	private byte villageConditions;

	public MiteWorldInfoData() {
		this.villageConditions = 0;
	}

	private MiteWorldInfoData(int villageConditions) {
		this.villageConditions = (byte) villageConditions;
	}

	public int villageConditions() {
		return this.villageConditions;
	}

	public void setVillageConditions(int villageConditions) {
		this.villageConditions = (byte) villageConditions;
		this.setDirty();
	}

	/** canonical {@code als.fullfillVillageCondition(condition)}：位掩码或入。 */
	public void fullfillVillageCondition(int condition) {
		setVillageConditions(this.villageConditions | condition);
	}

	/**
	 * canonical {@code als.fullfillVillageCondition(condition, world_server):271-273}：位掩码或入后向
	 * **该维度全体玩家**广播 {@code ef(7, village_conditions)}（不限于数值变化）。
	 */
	public void fullfillVillageCondition(int condition, ServerLevel level) {
		fullfillVillageCondition(condition);
		broadcast(this.villageConditions, level);
	}

	/** R196 {@code hn:66-84}/{@code jv.syncClientPlayer:1473}：向单个玩家发送当前权威值。 */
	public void syncTo(ServerPlayer player) {
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				new MiteVillageConditionPayload(this.villageConditions));
	}

	private static void broadcast(int conditions, ServerLevel level) {
		MiteVillageConditionPayload payload = new MiteVillageConditionPayload(conditions);

		// R196 sendPacketToAllPlayersInThisDimension：只发当前维度内的玩家。
		for (ServerPlayer player : net.fabricmc.fabric.api.networking.v1.PlayerLookup.level(level)) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
		}
	}

	/** 世界级共享存储（R196 {@code WorldInfoShared} 挂在主世界；维度 id 项恒 0）。 */
	public static MiteWorldInfoData of(net.minecraft.world.level.Level level) {
		return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
	}
}
