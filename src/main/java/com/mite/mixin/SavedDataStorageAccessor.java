package com.mite.mixin;

import net.minecraft.world.level.storage.SavedDataStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.nio.file.Path;

/** 最小 accessor：暴露 SavedDataStorage 的真实目录，供 MiteReleaseStore 绑定同一可信目录（不新建第二个 storage）。 */
@Mixin(SavedDataStorage.class)
public interface SavedDataStorageAccessor {
	@Accessor("dataFolder")
	Path mite$getDataFolder();
}
