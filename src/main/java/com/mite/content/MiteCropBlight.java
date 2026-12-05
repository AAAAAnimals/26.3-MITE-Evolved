package com.mite.content;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** R196 anr metadata bit8 的现代持久化适配。 */
public final class MiteCropBlight extends SavedData {
	private static final Codec<MiteCropBlight> CODEC = Codec.unboundedMap(Codec.STRING, Codec.BOOL)
			.xmap(MiteCropBlight::new, value -> value.entries);
	public static final SavedDataType<MiteCropBlight> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "crop_blight"), MiteCropBlight::new,
			CODEC, DataFixTypes.SAVED_DATA_MAP_DATA);
	private final Map<String, Boolean> entries;
	public MiteCropBlight() { entries = new HashMap<>(); }
	private MiteCropBlight(Map<String, Boolean> entries) { this.entries = new HashMap<>(entries); }
	private static String key(BlockPos pos) { return pos.getX() + "," + pos.getY() + "," + pos.getZ(); }
	public boolean isBlighted(BlockPos pos) { return entries.getOrDefault(key(pos), false); }
	public void setBlighted(BlockPos pos, boolean value) {
		if (value) entries.put(key(pos), true); else entries.remove(key(pos));
		setDirty();
	}
}
