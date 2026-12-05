package com.mite.mixin;

import com.mite.world.map.MiteWorldMapHolder;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 世界地图栅格生命周期。
 *
 * <ul>
 *   <li>{@code tick} TAIL ⇒ {@code js.java:157-175}：R196 在 {@code super.b()}（世界 tick）之后
 *       （{@code :169}）主世界且映射开启时创建 {@link com.mite.world.map.MiteWorldMap}，
 *       随后每 tick {@code writeToFileProgressively(false)}（{@code :173-175}，每 1200 tick 完成一次落盘）；</li>
 *   <li>{@code <init>} TAIL ⇒ {@code js.java:1276} {@code WorldMap.deleteMapFile(this)}：世界创建时删旧图。</li>
 * </ul>
 */
@Mixin(ServerLevel.class)
public abstract class R196ServerLevelMapMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void mite$worldMapTick(final BooleanSupplier haveTime, final CallbackInfo ci) {
        MiteWorldMapHolder.tick((ServerLevel) (Object) this);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mite$deleteMapFileOnWorldCreation(final CallbackInfo ci) {
        MiteWorldMapHolder.deleteMapFile((ServerLevel) (Object) this);
    }
}
