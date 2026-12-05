package com.mite.content;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * R196 世界级成就表（canonical {@code WorldInfoShared.achievements:44} + {@code hasAchievementUnlocked:385-387}
 * + {@code unlockAchievement:389-401} + {@code getWorldAchievement:411-413} +
 * {@code haveAchievementsBeenUnlockedByOtherPlayers:415-424} + NBT {@code aee:233-239/339-346}）——工单 #38。
 *
 * <p>以 {@code achievement}（按 {@code statId}）为键的 map；解锁时若未解锁则记录 `(username, day)`，并可广播
 * （Packet93 端口未接）。NBT：{@code achievements} = 记录列表。
 *
 * <p><b>登记（适配）</b>：① 键以 `statId`（int）表达（R196 以 `ko` 对象身份；端口 {@code MiteAchievement} 因
 * {@code setFlipped}/{@code special} 会生成新实例，故不可按对象身份）；② Packet93 同步未接。
 */
public final class MiteWorldAchievements extends SavedData {
	public static final Codec<MiteWorldAchievements> CODEC = MiteWorldAchievement.CODEC.listOf()
			.xmap(MiteWorldAchievements::new, MiteWorldAchievements::entries);

	public static final SavedDataType<MiteWorldAchievements> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "world_achievements"),
			MiteWorldAchievements::new,
			CODEC,
			DataFixTypes.LEVEL);

	private final Map<Integer, MiteWorldAchievement> achievements = new LinkedHashMap<>();

	public MiteWorldAchievements() {
	}

	private MiteWorldAchievements(List<MiteWorldAchievement> entries) {
		for (MiteWorldAchievement entry : entries) {
			this.achievements.put(entry.statId(), entry);
		}
	}

	private List<MiteWorldAchievement> entries() {
		return new ArrayList<>(this.achievements.values());
	}

	/** R196 {@code WorldInfoShared.hasAchievementUnlocked:385-387}。 */
	public boolean hasAchievementUnlocked(MiteAchievement achievement) {
		return this.achievements.containsKey(achievement.statId());
	}

	/** R196 {@code WorldInfoShared.unlockAchievement:389-397}（{@code update_clients} 分支/Packet93 未接）。 */
	public void unlockAchievement(MiteAchievement achievement, String username, int day) {
		if (!this.hasAchievementUnlocked(achievement)) {
			this.achievements.put(achievement.statId(), new MiteWorldAchievement(achievement, username, day));
			this.setDirty();
		}
	}

	/** R196 {@code WorldInfoShared.unlockAchievement:399-401}（{@code player.bu} / {@code getDayOfWorld()}）。 */
	public void unlockAchievement(MiteAchievement achievement, ServerPlayer player) {
		this.unlockAchievement(achievement, player.getName().getString(), MiteWorldAchievements.dayOfWorld(player.level()));
	}

	/** R196 {@code WorldInfoShared.getWorldAchievement:411-413}。 */
	public MiteWorldAchievement getWorldAchievement(MiteAchievement achievement) {
		return this.achievements.get(achievement.statId());
	}

	/** R196 {@code WorldInfoShared.haveAchievementsBeenUnlockedByOtherPlayers:415-424}。 */
	public boolean haveAchievementsBeenUnlockedByOtherPlayers(ServerPlayer player) {
		String username = player.getName().getString();

		for (MiteWorldAchievement entry : this.achievements.values()) {
			if (!username.equals(entry.username())) {
				return true;
			}
		}

		return false;
	}

	/** R196 {@code WorldInfoShared.getAchievements:407-409}（端口以记录列表表达）。 */
	public List<MiteWorldAchievement> getAchievements() {
		return this.entries();
	}

	/**
	 * R196 {@code Packet93WorldAchievement} 的**登录全量同步**（WorldInfoShared 在玩家加入时把世界成就状态
	 * 下发给该玩家；canonical `jv`/`WorldInfoShared` 同步点）——逐条 {@link MiteWorldAchievementPayload} 发送。
	 */
	public void syncTo(ServerPlayer player) {
		for (MiteWorldAchievement record : this.achievements.values()) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
					new MiteWorldAchievementPayload(record.statId(), record.username(), record.day()));
		}
	}

	/** R196 {@code abw.getDayOfWorld()}：{@code (总世界时间 + 6000)/24000 + 1}。 */
	public static int dayOfWorld(net.minecraft.world.level.Level level) {
		return (int) ((level.getGameTime() + 6000L) / 24000L) + 1;
	}

	public static MiteWorldAchievements of(ServerLevel level) {
		return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
	}
}
