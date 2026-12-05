package com.mite.content;

import net.minecraft.CrashReportCategory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;

/** Both Level.levelData and ServerLevel.serverLevelData receive this same constructor argument. */
public final class MiteDimensionLevelData implements ServerLevelData {
    private final ServerLevelData original;
    private final int index;
    private final MiteDimensionTimesData shared;
    private ServerLevel level;

    public MiteDimensionLevelData(ServerLevelData original, int index, MiteDimensionTimesData shared) {
        this.original = original;
        this.index = index;
        this.shared = shared;
    }

    public void bind(ServerLevel level) {
        this.level = level;
        refreshTimeDependentCaches(level);
    }

    /** Original worldData.overworldData is the host Primary age; never the gated canonical cache. */
    public static long hostPrimaryTime(net.minecraft.server.MinecraftServer server) {
        return server.getWorldData().overworldData().getGameTime();
    }

    /** Host-only Primary root for unrelated DerivedLevelData dimensions; never called by a MITE setter/replay. */
    public void advanceHostPrimaryTime() {
        if (index == 0) original.setGameTime(original.getGameTime() + 1L);
    }

    @Override public long getGameTime() { return shared.get(index); }
    @Override public void setGameTime(long time) {
        shared.set(index, time);
        // WorldInfoShared.setTotalWorldTime updates this world's consumers in the same setter call.
        if (level != null) refreshTimeDependentCaches(level);
    }

    /** Moon/weather getters already key their results by getGameTime/getOverworldClockTime. */
    public static void refreshTimeDependentCaches(Level level) {
        level.environmentAttributes().invalidateTickCache();
        // Also refreshes W07R196Light through the existing LevelSkyBrightnessMixin TAIL.
        level.updateSkyBrightness();
    }

    /** Sleep, replay and ordinary ticks use the actual LevelData setter, without clamping signed longs. */
    public static void setTime(ServerLevel level, long time) {
        ((ServerLevelData) level.getLevelData()).setGameTime(time);
    }

    @Override public LevelData.RespawnData getRespawnData() { return original.getRespawnData(); }
    @Override public void setSpawn(LevelData.RespawnData spawn) { original.setSpawn(spawn); }
    @Override public String getLevelName() { return original.getLevelName(); }
    @Override public GameType getGameType() { return original.getGameType(); }
    @Override public void setGameType(GameType gameType) { original.setGameType(gameType); }
    @Override public boolean isInitialized() { return original.isInitialized(); }
    @Override public void setInitialized(boolean initialized) { original.setInitialized(initialized); }
    @Override public boolean isAllowCommands() { return original.isAllowCommands(); }
    @Override public void setAllowCommands(boolean allowCommands) { original.setAllowCommands(allowCommands); }
    @Override public boolean isHardcore() { return original.isHardcore(); }
    @Override public Difficulty getDifficulty() { return original.getDifficulty(); }
    @Override public boolean isDifficultyLocked() { return original.isDifficultyLocked(); }
    @Override public void fillCrashReportCategory(CrashReportCategory category, LevelHeightAccessor height) {
        original.fillCrashReportCategory(category, height);
    }
}
