package com.mite.mixin;

import com.mite.content.MiteDimensionLevelData;
import com.mite.content.MiteDimensionTimesData;
import java.util.List;
import java.util.concurrent.Executor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ServerLevel:228-244: wrap before super() so both data fields have the same authority. */
@Mixin(ServerLevel.class)
public abstract class MiteDimensionLevelDataMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static ServerLevelData mite$dimensionData(ServerLevelData original,
            MinecraftServer server, Executor executor, LevelStorageSource.LevelStorageAccess storage,
            ServerLevelData data, ResourceKey<Level> dimension, LevelStem stem, boolean debug,
            long biomeZoomSeed, List<CustomSpawner> spawners, boolean tickTime) {
        int index = MiteDimensionTimesData.index(dimension);
        return index < 0 ? original : new MiteDimensionLevelData(original, index, MiteDimensionTimesData.of(server));
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mite$bindDimensionData(MinecraftServer server, Executor executor,
            LevelStorageSource.LevelStorageAccess storage, ServerLevelData data,
            ResourceKey<Level> dimension, LevelStem stem, boolean debug, long biomeZoomSeed,
            List<CustomSpawner> spawners, boolean tickTime, CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (self.getLevelData() instanceof MiteDimensionLevelData wrapped) wrapped.bind(self);
    }
}
