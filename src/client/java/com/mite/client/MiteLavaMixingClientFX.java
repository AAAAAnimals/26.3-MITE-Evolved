package com.mite.client;

import com.mite.content.MiteLavaMixingFXPayload;
import com.mite.content.MiteR196BlockFxClientFX;
import com.mite.mixin.client.R196ClientPacketRandomAccessor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;

/**
 * bcw.handleBlockFX:1681-1686（lava_mixing_with_water）。
 *
 * <p>第45批：与 {@link MiteR196BlockFx} 共用同一份 {@link MiteR196BlockFxClientFX} 解释器
 * （该 payload 与 {@code r196_block_fx kind=0} 在 canonical 里是同一分支），避免两份实现漂移。
 */
public final class MiteLavaMixingClientFX {
    private MiteLavaMixingClientFX() { }

    public static void receive(MiteLavaMixingFXPayload payload, ClientLevel level, ClientPacketListener connection) {
        if (level == null || connection == null) return;
        var random = ((R196ClientPacketRandomAccessor) connection).mite$packetRandom();
        MiteR196BlockFxClientFX.Sink sink = new MiteR196BlockFxClientFX.Sink() {
            @Override public void particle(String name, double x, double y, double z, double dx, double dy, double dz) {
                MiteW10SnowballFX.canonicalParticle(level, name, x, y, z, dx, dy, dz);
            }
            @Override public void fizz(double x, double y, double z, float volume, float pitch) {
                MiteW10SnowballFX.fizz(level, x, y, z, volume, pitch);
            }
        };
        MiteR196BlockFxClientFX.receive(MiteR196BlockFxClientFX.LAVA_MIXING_WITH_WATER,
                payload.x(), payload.y(), payload.z(), sink, random);
    }
}