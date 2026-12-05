package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

/**
 * 蘑菇施肥的「逐阶段生长」进度（MITE R196 {@code apj.java:157-210}）。
 *
 * <p>R196 的蘑菇用方块 metadata 低位记录 growth，{@code apj.getGrowthBits()} 返回的是**掩码 3**
 * （{@code getGrowth(metadata) = metadata & 3}），{@code getMaxGrowth()} 直接返回 3，{@code isMature} 即 growth==3。
 * 每次施肥先 {@code incrementGrowth}，**未到 3 只推进进度、不生成巨型蘑菇**；到 3 才尝试生成，失败则保留成熟值
 * （{@code apj.java:186-208}）。现代蘑菇方块没有 growth 状态，这里用**随维度存档持久化**的
 * 位置→进度映射复刻同一语义；方块被移除时由 {@code MushroomGrowthClearMixin} 清除对应条目。
 */
public class MiteMushroomGrowth extends SavedData {
	/** apj.getMaxGrowth()==3（getGrowthBits() 返回掩码 3），成熟即 growth==3。 */
	public static final int MAX_GROWTH = 3;

	private static final Codec<MiteMushroomGrowth> CODEC =
			Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(MiteMushroomGrowth::new, MiteMushroomGrowth::entries);

	public static final SavedDataType<MiteMushroomGrowth> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "mushroom_growth"),
			MiteMushroomGrowth::new, CODEC, DataFixTypes.SAVED_DATA_MAP_DATA);

	private final Map<String, Integer> entries;

	public MiteMushroomGrowth() {
		this.entries = new HashMap<>();
	}

	private MiteMushroomGrowth(Map<String, Integer> entries) {
		this.entries = new HashMap<>(entries);
	}

	private Map<String, Integer> entries() {
		return this.entries;
	}

	private static String key(BlockPos pos) {
		return pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	public int growth(BlockPos pos) {
		// 旧存档可能残留 4..7；按原版 getGrowth(metadata)=metadata & 3 归一化。
		return this.entries.getOrDefault(key(pos), 0) & MAX_GROWTH;
	}

	public void setGrowth(BlockPos pos, int value) {
		this.entries.put(key(pos), value & MAX_GROWTH);
		this.setDirty();
	}

	public void clear(BlockPos pos) {
		if (this.entries.remove(key(pos)) != null) {
			this.setDirty();
		}
	}
}
