package com.mite.mixin;

import com.mite.world.map.MiteMapSurveyState;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * {@code alj.world_map_survey_finished} 的端口载体（见 {@link MiteMapSurveyState}）。
 *
 * <p>R196 {@code yh.java:55-57} 用它保证"地图物品覆盖 128 半径的世界地图测绘"只做一次并记住是否测完；
 * 现代 {@code HoldingPlayer}（{@code MapItemSavedData.java:484-...}）没有对应字段。
 */
@Mixin(targets = "net.minecraft.world.level.saveddata.maps.MapItemSavedData$HoldingPlayer")
public abstract class R196HoldingPlayerMixin implements MiteMapSurveyState {
    @Unique
    private boolean mite$worldMapSurveyFinished;

    @Override
    public boolean mite$worldMapSurveyFinished() {
        return this.mite$worldMapSurveyFinished;
    }

    @Override
    public void mite$setWorldMapSurveyFinished(final boolean finished) {
        this.mite$worldMapSurveyFinished = finished;
    }

    /** 显式引用目标类型，避免导入被误删（mixin targets 字符串式）。 */
    @SuppressWarnings("unused")
    private MapItemSavedData mite$owner() {
        return null;
    }
}
