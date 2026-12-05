package com.mite.client;

import com.mite.content.MiteR196EntityFxClientFX;
import com.mite.content.MiteR196EntityFxPayload;
import com.mite.mixin.client.R196ClientPacketRandomAccessor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;

/**
 * Installs the R196 EnumEntityFX sink against the live connection (bcw.handleEntityFX:1760-1797).
 * Particle/sound construction is shared with the W10 snowball sink so the R196 atlas, lifetimes and
 * culling gate have exactly one implementation.
 */
public final class MiteR196EntityFx {
    private MiteR196EntityFx() { }

    public static void receive(MiteR196EntityFxPayload payload, ClientLevel level, ClientPacketListener connection) {
        if (level == null || connection == null) return;
        // bcw:1761-1762: an unknown entity id makes the whole handler return without any draw.
        var entity = level.getEntity(payload.entityId());
        if (entity == null) return;
        var packetRandom = ((R196ClientPacketRandomAccessor) connection).mite$packetRandom();
        MiteR196EntityFxClientFX.installCanonicalSink(new MiteR196EntityFxClientFX.Sink() {
            @Override public void particle(String name, double x, double y, double z,
                    double dx, double dy, double dz) {
                MiteW10SnowballFX.canonicalParticle(level, name, x, y, z, dx, dy, dz);
            }
            @Override public void fizz(double x, double y, double z, float volume, float pitch) {
                MiteW10SnowballFX.fizz(level, x, y, z, volume, pitch);
            }
        }, packetRandom);
        MiteR196EntityFxClientFX.receive(level, payload.kind(), entity);
    }
}
