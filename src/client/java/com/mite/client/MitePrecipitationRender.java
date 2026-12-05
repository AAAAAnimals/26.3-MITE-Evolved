package com.mite.client;

import com.mite.content.MiteRngTables;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/** bfe:1189/1296-1316, abw:6197-6207. Values remain floats in the original evaluation order. */
public final class MitePrecipitationRender {
    private MitePrecipitationRender() {}
    private static int ticks;
    public static void tick() { ticks++; }
    public static float time(float partialTick) { return ticks + partialTick; }
    public static float snowU(int type, float time, MiteRngTables table, int index) {
        return type == 0 ? table.int32[index] / 32.0F
                : 1.0F + time * table.float1MinusFloat1[index] * (type == 1 ? .004F : type == 2 ? .008F : .012F);
    }
    public static float snowV(int type, float time, float partialTick, MiteRngTables table, int index) {
        return snowPhase(partialTick) + snowVertical(type, time, table, index);
    }
    public static float snowPhase(float partialTick) { return ((ticks & 511) + partialTick) / 512.0F; }
    public static float snowVertical(int type, float time, MiteRngTables table, int index) {
        float vertical = time * (type == 3 ? .003F : .004F);
        vertical += table.float1[index];
        return vertical;
    }
    public static double renderTop(ClientLevel level, int x, int bottom, int z) {
        var at = new BlockPos(x, bottom - 1, z);
        var state = level.getBlockState(at);
        var shape = state.getShape(level, at);
        return at.getY() + (shape.isEmpty() ? (state.isAir() ? 0.0 : 1.0)
                : shape.max(net.minecraft.core.Direction.Axis.Y));
    }
}
