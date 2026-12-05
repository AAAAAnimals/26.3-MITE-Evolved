package com.mite.mixin;

import com.mite.world.map.MiteMapFactory;
import com.mite.world.map.MiteMapRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 地图物品入口移植。
 *
 * <ul>
 *   <li>{@code update}（{@code MapItem.java:88-201}）整体换成 {@link MiteMapRenderer#update}
 *       —— 移植自 {@code yh.java:40-199}，差异见该类的类注释；</li>
 *   <li>{@code createNewSavedData}（{@code MapItem.java:73-86}）整体换成 {@link MiteMapFactory#create}
 *       —— 移植自 {@code yh.java:21-38}（scale 3 + 世界出生点 + R196 取整）。</li>
 * </ul>
 */
@Mixin(MapItem.class)
public abstract class R196MapItemMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void mite$updateR196(final Level level, final Entity entity, final MapItemSavedData data,
            final CallbackInfo ci) {
        MiteMapRenderer.update(level, entity, data);
        ci.cancel();
    }

    @Inject(method = "createNewSavedData", at = @At("HEAD"), cancellable = true)
    private static void mite$createR196(final ServerLevel level, final int originX, final int originZ,
            final int scale, final boolean trackingPosition, final boolean unlimitedTracking,
            final ResourceKey<Level> dimension, final CallbackInfoReturnable<MapId> cir) {
        // R196 yh.java:21-38 完全忽略调用方坐标（玩家位置），改用世界出生点；scale 恒 3。
        final MapItemSavedData data = MiteMapFactory.create(level, trackingPosition, unlimitedTracking);
        final MapId id = level.getFreeMapId();
        level.setMapData(id, data);
        cir.setReturnValue(id);
    }
}
