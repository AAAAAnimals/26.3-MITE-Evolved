package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * O-294（FS-TIME-04 配套）：R196 {@code WorldInfoShared} 的两个"已到访"标志。
 *
 * <pre>
 * als.setUnderworldVisited:280-282 / getUnderworldHasBeenVisited:284-286
 * als.setNetherVisited:288-290     / getNetherHasBeenVisited:292-294
 * 置位点：jv.b(dimension):986-993  —— 玩家**进入目标维度**时置位（目的地 isUnderworld / isTheNether）
 * 消费点：js.shouldTimeProgress:123-143 —— 独立服的下界/地下世界只有"到访过"才推进时间
 * </pre>
 *
 * <p>端口用世界级 {@link SavedData}（挂在主世界 data storage）持久化一个 byte 位掩码：
 * bit0 = 下界到访、bit1 = 地下世界到访。新世界默认 0。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteWorldVisitData extends SavedData {
	public static final int NETHER_VISITED = 1;
	public static final int UNDERWORLD_VISITED = 2;

	public static final Codec<MiteWorldVisitData> CODEC = Codec.INT.xmap(
			MiteWorldVisitData::new,
			data -> (int) data.flags);

	public static final SavedDataType<MiteWorldVisitData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "world_visits"),
			MiteWorldVisitData::new,
			CODEC,
			DataFixTypes.LEVEL);

	private byte flags;

	public MiteWorldVisitData() {
		this.flags = 0;
	}

	private MiteWorldVisitData(int flags) {
		this.flags = (byte) flags;
	}

	public boolean netherVisited() {
		return (this.flags & NETHER_VISITED) != 0;
	}

	public boolean underworldVisited() {
		return (this.flags & UNDERWORLD_VISITED) != 0;
	}

	/** canonical {@code als.setNetherVisited:288-290}。 */
	public void setNetherVisited() {
		if (!netherVisited()) {
			this.flags |= NETHER_VISITED;
			this.setDirty();
		}
	}

	/** canonical {@code als.setUnderworldVisited:280-282}。 */
	public void setUnderworldVisited() {
		if (!underworldVisited()) {
			this.flags |= UNDERWORLD_VISITED;
			this.setDirty();
		}
	}

	/** R196 挂在主世界 WorldInfo（{@code als.shared}）⇒ 端口固定存主世界。 */
	public static MiteWorldVisitData of(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}
}
