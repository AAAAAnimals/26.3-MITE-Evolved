package com.mite.mixin;

import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 访问 {@link MapItemSavedData} 的私有构造器（{@code MapItemSavedData.java:84-100}）。
 *
 * <p>R196 地图的中心/scale 是可变字段 {@code ali.a/b/d}；现代改成
 * {@code public final int centerX/centerZ} 与 {@code public final byte scale}
 * （{@code MapItemSavedData.java:63-68}），只能经构造器设定。公共工厂
 * {@code createFresh}（{@code :130-144}）的中心算法与 R196 不同（见
 * {@code com.mite.world.map.MiteMapFactory}），因此需要"任意中心"的构造入口。
 */
@Mixin(MapItemSavedData.class)
public interface R196MapItemSavedDataCtor {
    /** 转发到 {@code MapItemSavedData(int, int, byte, boolean, boolean, boolean, ResourceKey)}。 */
    @Invoker("<init>")
    static MapItemSavedData mite$new(final int centerX, final int centerZ, final byte scale,
            final boolean trackingPosition, final boolean unlimitedTracking, final boolean locked,
            final ResourceKey<Level> dimension) {
        throw new AssertionError("mixin invoker not applied");
    }

    /**
     * {@code MapItemSavedData.decorations}（{@code MapItemSavedData.java:74}，私有
     * {@code LinkedHashMap<String, MapDecoration>}，即 R196 {@code ali.g}）。
     *
     * <p>R196 图标包（{@code alj.java:34-43}）按插入序逐项发 3 字节；端口在
     * {@code R196MapItemSavedDataMixin#mite$iconPacket} 里需要读同一份表。
     */
    @Accessor("decorations")
    Map<String, MapDecoration> mite$decorations();

    /**
     * {@code MapItemSavedData.carriedByPlayers}（{@code MapItemSavedData.java:72}），
     * 即 R196 {@code ali.i}（{@code Map<Player, alj>}）。
     *
     * <p>{@code ali.java:143-145}：{@code i.get(player) == null} 时直接返回 null（该玩家不追踪此图），
     * 端口据此在 {@code getUpdatePacket} 里保持同样行为。
     */
    @Accessor("carriedByPlayers")
    Map<Player, ?> mite$carriedByPlayers();
}
