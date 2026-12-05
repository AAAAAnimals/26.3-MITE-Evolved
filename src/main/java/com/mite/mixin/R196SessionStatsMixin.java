package com.mite.mixin;

import com.mite.content.MiteSessionStats;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 会话统计 createWorld / loadWorld 的判别点（A-03 PART2）。
 *
 * <p>canonical：`avb.java:198`（新建世界流程 +createWorld）、`awh.java:141`（读档载入 +loadWorld）。
 * 宿主没有对应的“世界由 GUI 新建/载入”回调，但 `MinecraftServer.createLevels` 本身在
 * `server/MinecraftServer.java:430` 用 `levelData.isInitialized()` 区分首次初始化与读档，
 * 且该标志在 HEAD 时仍是磁盘上的原值（430-449 之后才置真）⇒ HEAD 抓取即得 canonical 的判别。
 */
@Mixin(MinecraftServer.class)
public abstract class R196SessionStatsMixin {
    @Inject(method = "createLevels", at = @At("HEAD"))
    private void mite$r196CaptureWorldCreation(final CallbackInfo ci) {
        MinecraftServer self = (MinecraftServer) (Object) this;
        // canonical avb.java:198 vs awh.java:141：未初始化 = 新建世界，已初始化 = 读档载入。
        MiteSessionStats.setWorldCreatedThisSession(!self.getWorldData().overworldData().isInitialized());
    }
}
