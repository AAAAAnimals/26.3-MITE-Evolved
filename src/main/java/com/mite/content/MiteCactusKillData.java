package com.mite.content;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Modern persistence adapter for ang's low-three-bit sand metadata counter (0..7). */
public final class MiteCactusKillData extends SavedData {
	private static final Codec<MiteCactusKillData> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
			.xmap(MiteCactusKillData::new, value -> value.entries);
	public static final SavedDataType<MiteCactusKillData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "cactus_kills"), MiteCactusKillData::new,
			CODEC, DataFixTypes.SAVED_DATA_MAP_DATA);
	private final Map<String, Integer> entries;
	public MiteCactusKillData() { entries = new HashMap<>(); }
	private MiteCactusKillData(Map<String, Integer> entries) { this.entries = new HashMap<>(entries); }
	private static String key(BlockPos pos) { return pos.getX() + "," + pos.getY() + "," + pos.getZ(); }
	public int get(BlockPos pos) { return entries.getOrDefault(key(pos), 0) & 7; }
	public void set(BlockPos pos, int value) {
		String key = key(pos);
		if (value == 0) entries.remove(key); else entries.put(key, value & 7);
		setDirty();
	}
}
