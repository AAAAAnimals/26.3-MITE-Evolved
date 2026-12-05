package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** WorldInfoShared:94-96,272-274,430-445: one shared, persisted array of four signed longs. */
public final class MiteDimensionTimesData extends SavedData {
    public static final Codec<MiteDimensionTimesData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("Time0", 0L).forGetter(data -> data.times[0]),
            Codec.LONG.optionalFieldOf("Time1", 0L).forGetter(data -> data.times[1]),
            Codec.LONG.optionalFieldOf("Time2", 0L).forGetter(data -> data.times[2]),
            Codec.LONG.optionalFieldOf("Time3", 0L).forGetter(data -> data.times[3])
    ).apply(instance, MiteDimensionTimesData::new));
    public static final SavedDataType<MiteDimensionTimesData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("mite", "dimension_times"), MiteDimensionTimesData::new,
            CODEC, DataFixTypes.LEVEL);

    private final long[] times;

    public MiteDimensionTimesData() { this(0L, 0L, 0L, 0L); }
    private MiteDimensionTimesData(long overworld, long nether, long end, long underworld) {
        times = new long[] {overworld, nether, end, underworld};
    }

    /** MinecraftServer:1253-1271. Unrelated dimensions retain the host implementation. */
    public static int index(ResourceKey<Level> dimension) {
        if (dimension.equals(Level.OVERWORLD)) return 0;
        if (dimension.equals(Level.NETHER)) return 1;
        if (dimension.equals(Level.END)) return 2;
        if (MitePortalContract.UNDERWORLD_KEY.equals(dimension)) return 3;
        return -1;
    }

    public static MiteDimensionTimesData of(MinecraftServer server) {
        // This storage exists before ServerLevel construction; never recurse through server.overworld().
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public long get(int index) { return times[index]; }
    public void set(int index, long time) {
        times[index] = time;
        setDirty();
    }
    public long[] snapshot() { return times.clone(); }
}
