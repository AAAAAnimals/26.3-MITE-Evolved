package com.mite.mixin;

import com.mite.content.MiteCustomSpawnerFilter;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CustomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Filter the one List argument before ServerLevel stores its vanilla snapshot. */
@Mixin(ServerLevel.class)
public abstract class R196RemovedCustomSpawnerMixin {
    @ModifyVariable(
        method = "<init>(Lnet/minecraft/server/MinecraftServer;Ljava/util/concurrent/Executor;Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;Lnet/minecraft/world/level/storage/ServerLevelData;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/level/dimension/LevelStem;ZJLjava/util/List;Z)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private static List<CustomSpawner> mite$r196RegisteredSpawners(List<CustomSpawner> original) {
        return MiteCustomSpawnerFilter.filter(original);
    }
}
