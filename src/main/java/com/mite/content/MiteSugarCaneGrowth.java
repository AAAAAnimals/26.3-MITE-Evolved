package com.mite.content;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.server.level.ServerLevel;

/** aqe.java 的16阶段甘蔗进度；现代甘蔗无 metadata，使用维度SavedData保存。 */
public final class MiteSugarCaneGrowth extends SavedData {
	private static final Codec<MiteSugarCaneGrowth> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
			.xmap(MiteSugarCaneGrowth::new, value -> value.entries);
	public static final SavedDataType<MiteSugarCaneGrowth> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "sugar_cane_growth"), MiteSugarCaneGrowth::new,
			CODEC, DataFixTypes.SAVED_DATA_MAP_DATA);
	private final Map<String, Integer> entries;
	public MiteSugarCaneGrowth() { this.entries = new HashMap<>(); }
	private MiteSugarCaneGrowth(Map<String, Integer> entries) { this.entries = new HashMap<>(entries); }
	private static String key(BlockPos pos) { return pos.getX() + "," + pos.getY() + "," + pos.getZ(); }
	public int stage(BlockPos pos) { return entries.getOrDefault(key(pos), 0) & 15; }
	public boolean contains(BlockPos pos) { return entries.containsKey(key(pos)); }
	public void setStage(BlockPos pos, int value) { entries.put(key(pos), value & 15); setDirty(); }
	public void clear(BlockPos pos) { if (entries.remove(key(pos)) != null) setDirty(); }
	public void clearColumn(ServerLevel level, BlockPos pos) {
		for (int y = level.getMinY(); y <= level.getMaxY(); y++) clear(new BlockPos(pos.getX(), y, pos.getZ()));
	}
}
