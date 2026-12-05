package com.mite.world.map;

/**
 * {@code MapItemSavedData.HoldingPlayer} 的 R196 附加状态（{@code alj.world_map_survey_finished}）。
 *
 * <p>canonical {@code alj.java}：每个持有玩家一份 patch 状态，其中
 * {@code boolean world_map_survey_finished}（{@code alj.java:...}）在
 * {@code yh.java:55-57} 首次满足 {@code d >= 60} 时置位：
 * <pre>
 * if (var12.d >= 60 &amp;&amp; !var12.world_map_survey_finished &amp;&amp; par1World instanceof js)
 *    var12.world_map_survey_finished = ((js)par1World).addWorldMapSurvey(a, b, 128, true) == 0;
 * </pre>
 * 现代 {@code HoldingPlayer}（{@code MapItemSavedData.java:484}）没有该字段，
 * 由 {@code com.mite.mixin.R196HoldingPlayerMixin} 以 {@code @Unique} 字段补上。
 */
public interface MiteMapSurveyState {
    boolean mite$worldMapSurveyFinished();

    void mite$setWorldMapSurveyFinished(boolean finished);
}
