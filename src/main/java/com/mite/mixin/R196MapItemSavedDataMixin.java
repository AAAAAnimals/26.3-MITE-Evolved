package com.mite.mixin;

import com.mite.world.map.MiteMapFactory;
import com.mite.world.map.MiteMapPacketSync;
import com.mite.world.map.MiteMapSyncState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 地图数据语义：扩图取整（{@code yh.java:222-240}）与**逐列补丁**同步
 * （{@code ali.java:141-159} + {@code alj.java:25-84}）。
 *
 * <h2>扩图</h2>
 * canonical 复制旧图中心（{@code :233-235} {@code var5.a = var4.a; var5.b = var4.b; var5.c = var4.c;}）
 * 且只把 scale +1 夹到 4（{@code :228-231}）；现代 {@code MapItemSavedData.scaled()}
 * （{@code MapItemSavedData.java:161-163}）走 {@code createFresh}，会按新 size **重新取整中心**
 * （{@code :138-142}），导致扩图后中心偏移。此注入恢复 R196 语义。
 *
 * <h2>逐列补丁</h2>
 * R196 每 tick 只发**一列**：{@code col = f++ * 11 % 128}（{@code alj.java:64}），
 * 若 {@code b[col] >= 0} 则发 {@code {0, col, b[col], colors...}} 并把 {@code b/c} 置 -1
 * （{@code :65-80}）；首包只有 {@code {2, scale}}（{@code :26-30}）；
 * 图标包每 5 次调用一次且与上次逐字节相同则不发改发列（{@code :32-61}）。
 * 现代 {@code HoldingPlayer.nextUpdatePacket}（{@code MapItemSavedData.java:515-533}）
 * 发的是**脏矩形** + 装饰每 5 tick，字节级形态不同；这里在 {@code getUpdatePacket}
 * （{@code :360-363}，{@code HoldingPlayer} 唯一的外呼入口）接管，保持 R196 语义，
 * 帧格式仍用现代 {@code ClientboundMapItemDataPacket}（接口适配：单列 = width 1 的
 * {@code MapPatch}；图标 = {@code decorations} 字段；首包 = 空 patch 只带 scale）。
 */
@Mixin(MapItemSavedData.class)
public abstract class R196MapItemSavedDataMixin implements MiteMapPacketSync {
    /** {@code alj} 的 per-player 状态（{@code ali.i} = {@code Map<Player, alj>}）。 */
    @Unique
    private final Map<Player, MiteMapSyncState> mite$syncStates = new IdentityHashMap<>();

    @Unique
    private final Map<Player, Object> mite$holderIdentities = new IdentityHashMap<>();

    /** ali:80-106: a recreated holder gets a fresh alj, including its first scale packet. */
    @Unique
    private void mite$reconcileHolders() {
        final Map<Player, ?> holders = ((R196MapItemSavedDataCtor) (Object) this).mite$carriedByPlayers();
        this.mite$syncStates.keySet().removeIf(player -> !holders.containsKey(player));
        this.mite$holderIdentities.keySet().removeIf(player -> !holders.containsKey(player));
        for (final var entry : holders.entrySet()) {
            if (this.mite$holderIdentities.put(entry.getKey(), entry.getValue()) != entry.getValue()) {
                this.mite$syncStates.put(entry.getKey(), new MiteMapSyncState());
            }
        }
    }

    @Inject(method = "tickCarriedBy", at = @At("RETURN"))
    private void mite$reconcileTrackedPlayers(final org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        this.mite$reconcileHolders();
    }

    /** ali:70-95: player decorations have no equipment-based invisibility gate. */
    @Inject(method = "hasMapInvisibilityItemEquipped", at = @At("HEAD"), cancellable = true)
    private static void mite$noEquipmentMarkerFilter(final Player player, final CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    /** ali:109-111, als:72-73: both negative dimensions rotate from their own day time. */
    @Inject(method = "calculateRotation", at = @At("HEAD"), cancellable = true)
    private void mite$negativeDimensionRotation(final LevelAccessor level, final double rotation,
            final CallbackInfoReturnable<Byte> cir) {
        final var dimension = ((MapItemSavedData) (Object) this).dimension;
        if (level instanceof Level actualLevel && (dimension.equals(Level.NETHER)
                || dimension.equals(com.mite.content.MitePortalContract.UNDERWORLD_KEY))) {
            cir.setReturnValue(com.mite.world.map.MiteMapDecorationContract.negativeDimensionRotation(
                    actualLevel.getOverworldClockTime()));
        }
    }

    /**
     * {@code ali.java:98-108}：图内 marker 的字节坐标是 {@code (byte)(delta*2+0.5)}，
     * 在闭区间 {@code [-63,+63]} 上**不做饱和**。
     *
     * <p>现代 {@code clampMapCoordinate}（{@code MapItemSavedData.java:351-357}）先判
     * {@code <= -63 / >= 63} 再饱和到 {@code -128/127}，所以精确落在边界的玩家（或框架）
     * marker 比 R196 偏移 3/1 个字节单位。R196 的图内判定同样是闭区间
     * （{@code ali.java:100}），因此边界点仍属"图内"，坐标走原公式。
     *
     * <p>只覆盖图内区间；图外（{@code 63..320}）R196 也饱和到 {@code -128/127}
     * （{@code ali.java:113-129} 的 {@code var16*2+2.5 / var16*2+1}），与现代 clamp 相同。
     */
    @Inject(method = "clampMapCoordinate", at = @At("HEAD"), cancellable = true)
    private static void mite$r196InsideCoordinate(final float delta,
            final CallbackInfoReturnable<Byte> cir) {
        if (com.mite.world.map.MiteMapDecorationContract.inside(delta, delta)) {
            cir.setReturnValue(com.mite.world.map.MiteMapDecorationContract.coordinate(delta));
        }
    }

    /** {@code yh.java:222-240}：扩图复制中心。 */
    @Inject(method = "scaled", at = @At("HEAD"), cancellable = true)
    private void mite$scaledCopyCenter(final CallbackInfoReturnable<MapItemSavedData> cir) {
        cir.setReturnValue(MiteMapFactory.scaled((MapItemSavedData) (Object) this));
    }

    /** {@code ali.java:146-159}。 */
    @Override
    public void mite$markColumnDirty(final Player player, final int column, final int minRow,
            final int maxRow) {
        if (column < 0 || column > 127) {
            return;
        }
        // ali.java:151-157 对 f 里**每个** alj 都合并同一区间；这里同样遍历全部持有者状态，
        // 并保证触发渲染的玩家（yh.java:54 par3MapData.a(entity)）一定有一份 alj。
        this.mite$reconcileHolders();
        for (final MiteMapSyncState state : this.mite$syncStates.values()) {
            if (state.columnMin[column] < 0 || state.columnMin[column] > minRow) {
                state.columnMin[column] = minRow;
            }
            if (state.columnMax[column] < 0 || state.columnMax[column] < maxRow) {
                state.columnMax[column] = maxRow;
            }
        }
        ((MapItemSavedData) (Object) this).setDirty();          // ali.java:147 super.c()
    }

    /** {@code alj.java:25-84} 的逐 tick 发包；{@code getUpdatePacket}（{@code MapItemSavedData.java:360-363}）。 */
    @Inject(method = "getUpdatePacket", at = @At("HEAD"), cancellable = true)
    private void mite$r196UpdatePacket(final MapId id, final Player player,
            final CallbackInfoReturnable<Packet<?>> cir) {
        this.mite$reconcileHolders();
        // ali.java:143-145：该玩家不追踪此图（i.get(player) == null）⇒ 不发包。
        if (!((R196MapItemSavedDataCtor) (Object) this).mite$carriedByPlayers()
                .containsKey(player)) {
            cir.setReturnValue(null);
            return;
        }
        final MapItemSavedData self = (MapItemSavedData) (Object) this;
        final MiteMapSyncState state = this.mite$syncStates.computeIfAbsent(player,
                key -> new MiteMapSyncState());

        // alj.java:26-30：首包只有 {2, scale}。
        if (!state.scaleSent) {
            state.scaleSent = true;
            cir.setReturnValue(new ClientboundMapItemDataPacket(id, self.scale, self.locked,
                    (Collection<MapDecoration>) null, (MapItemSavedData.MapPatch) null));
            return;
        }

        // alj.java:32-61：--g < 0 出图标包；与上次逐字节相同则**落到列补丁**继续。
        if (--state.iconCounter < 0) {
            state.iconCounter = 4;                              // alj.java:33
            final byte[] icons = this.mite$iconPacket();
            final boolean identical = state.lastIconPacket != null
                    && Arrays.equals(state.lastIconPacket, icons);
            if (!identical) {
                state.lastIconPacket = icons;                   // alj.java:58
                cir.setReturnValue(new ClientboundMapItemDataPacket(id, self.scale, self.locked,
                        ((R196MapItemSavedDataCtor) (Object) this).mite$decorations().values(),
                        null));
                return;
            }
        }

        // alj.java:63-81：一列。
        final int column = state.columnCursor++ * 11 % 128;
        if (state.columnMin[column] >= 0) {
            final int startRow = state.columnMin[column];
            final int rows = state.columnMax[column] - startRow + 1;
            final byte[] colors = new byte[rows];
            for (int row = 0; row < rows; row++) {
                colors[row] = self.colors[column + (startRow + row) * 128];   // alj.java:73-75
            }
            state.columnMax[column] = -1;                       // alj.java:77-78
            state.columnMin[column] = -1;
            cir.setReturnValue(new ClientboundMapItemDataPacket(id, self.scale, self.locked, null,
                    new MapItemSavedData.MapPatch(column, startRow, 1, rows, colors)));
            return;
        }

        cir.setReturnValue(null);                               // alj.java:83
    }

    /** {@code alj.java:34-43}：3 字节/图标（{@code type<<4|rot}、x、y），顺序为 {@code ali.g} 的插入序。 */
    @Unique
    private byte[] mite$iconPacket() {
        final var decorations =
                ((R196MapItemSavedDataCtor) (Object) this).mite$decorations().values();
        final byte[] packet = new byte[decorations.size() * 3 + 1];
        packet[0] = 1;
        int index = 0;
        for (final MapDecoration decoration : decorations) {
            final int typeId = BuiltInRegistries.MAP_DECORATION_TYPE.getId(
                    decoration.type().value());
            packet[index * 3 + 1] = (byte) (typeId << 4 | decoration.rot() & 15);
            packet[index * 3 + 2] = decoration.x();
            packet[index * 3 + 3] = decoration.y();
            index++;
        }
        return packet;
    }
}
