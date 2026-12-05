package com.mite.client;

import com.mite.content.MiteParticleRng;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class MiteW10SnowballFX {
    private static final SoundEvent FIZZ = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("mite_w10", "random.fizz"));
    private MiteW10SnowballFX() { }
    /** bfl.doSpawnParticle: caller draws x/y/z first, then this culling gate, then bel/beg constructor draws. */
    public static void largeSmoke(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        particle(level, x, y, z, dx, dy, dz, true, 2.5F);
    }

    /**
     * EnumParticle name -> bfl.javaFX mapping (bfl:2345/2374/2384): explode=bdu, smoke=bel(1.0F),
     * largesmoke=bel(2.5F). Names are the R196 enum names, not host particle ids.
     */
    public static void canonicalParticle(ClientLevel level, String canonicalName,
            double x, double y, double z, double dx, double dy, double dz) {
        switch (canonicalName) {
            case "explode" -> particle(level, x, y, z, dx, dy, dz, false, 1.0F);
            case "smoke" -> particle(level, x, y, z, dx, dy, dz, true, 1.0F);
            case "largesmoke" -> particle(level, x, y, z, dx, dy, dz, true, 2.5F);
            default -> { }
        }
    }

    /** Pitch has already been drawn by the caller from the actual packet listener RNG. This method draws nothing. */
    public static void fizz(ClientLevel level, double x, double y, double z, float volume, float pitch) {
        level.playLocalSound(x, y, z, FIZZ, SoundSource.NEUTRAL, volume, pitch, false);
    }

    private static void particle(ClientLevel level, double x, double y, double z,
            double dx, double dy, double dz, boolean smoke, float smokeScale) {
        Minecraft client = Minecraft.getInstance();
        var camera = client.getCameraEntity();
        if (camera == null) return;
        // bfl:2300-2327: the decreased-setting draw precedes the distance gate.
        ParticleStatus status = client.options.particles().get();
        if (status == ParticleStatus.DECREASED && level.getRandom().nextInt(3) == 0) status = ParticleStatus.MINIMAL;
        double cx = camera.getX() - x, cy = camera.getY() - y, cz = camera.getZ() - z;
        if (cx * cx + cy * cy + cz * cz > 24.0 * 24.0 || status == ParticleStatus.MINIMAL) return;
        // F-0959 must supply the synchronized first-world table in multiplayer; never use replacement local RNG.
        if (!MiteParticleRng.isInitialized()) return;
        client.particleEngine.add(MiteW10SnowballParticle.create(level, x, y, z, dx, dy, dz, smoke, smokeScale));
    }
}
