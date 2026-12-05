package com.mite.client;

import com.mite.content.MiteFishingBite;
import com.mite.content.MiteFishingSoundPayload;
import com.mite.content.MiteParticleRng;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FishingHook;

/** ul tick is simulated on both sides; jo:13 is NOOP, so particles are client-local, never server broadcasts. */
public final class MiteFishingClientFX {
    private static final SoundEvent SPLASH = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("mite", "r196.fishing_splash"));
    private MiteFishingClientFX() { }

    public static void install() {
        MiteFishingBite.setClientSkillsEnabledSupplier(MiteSkillSettingsClient::skillsEnabled);
        MiteFishingBite.installClientFx(new MiteFishingBite.ClientFx() {
            @Override public void sound(FishingHook hook, float volume, float pitch) {
                if (hook.level() instanceof ClientLevel level) play(level, hook.getX(), hook.getY(), hook.getZ(), volume, pitch);
            }
            @Override public void particle(FishingHook hook, boolean bubble, double x, double y, double z,
                    double vx, double vy, double vz) {
                if (hook.level() instanceof ClientLevel level) add(level, bubble, x, y, z, vx, vy, vz);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(MiteFishingSoundPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> {
                ClientLevel level = context.client().level;
                if (level != null) play(level, payload.x(), payload.y(), payload.z(), payload.volume(), payload.pitch());
            });
        });
    }

    private static void play(ClientLevel level, double x, double y, double z, float volume, float pitch) {
        // Both the local ul:320 sound and the eo packet's quantized sound retain their own canonical path.
        // No listener, world, or newly allocated substitute RNG supplies the pitch here.
        // ClientLevel.playLocalSound consumes world.random.nextLong(), absent from bcw/bfl. Avoid that draw.
        Minecraft.getInstance().getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                SPLASH, SoundSource.NEUTRAL, volume, pitch, net.minecraft.util.RandomSource.create(0L), x, y, z));
    }

    private static void add(ClientLevel level, boolean bubble, double x, double y, double z,
            double vx, double vy, double vz) {
        Minecraft client = Minecraft.getInstance();
        var camera = client.getCameraEntity();
        if (camera == null) return;
        // bfl:2296-2331: settings draw (world RNG), distance gate, then constructor (its own entity RNG).
        ParticleStatus status = client.options.particles().get();
        if (status == ParticleStatus.DECREASED && level.getRandom().nextInt(3) == 0) status = ParticleStatus.MINIMAL;
        double dx = camera.getX() - x, dy = camera.getY() - y, dz = camera.getZ() - z;
        if (dx * dx + dy * dy + dz * dz > 24.0 * 24.0 || status == ParticleStatus.MINIMAL) return;
        // Shared first-world RNG.float_1 seed/table synchronization is F0959's explicit dependency.
        if (!MiteParticleRng.isInitialized()) return;
        client.particleEngine.add(MiteFishingParticle.create(level, bubble, x, y, z, vx, vy, vz));
    }
}
