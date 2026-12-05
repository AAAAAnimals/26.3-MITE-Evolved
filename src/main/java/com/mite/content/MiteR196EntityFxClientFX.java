package com.mite.content;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Canonical client interpreter for Packet85SimpleSignal/EnumEntityFX handlers.
 * bcw.handleEntityFX:1760-1797 + nn.spawnParticles:654-688 + nn.spawnSteamParticles:718-728.
 * Every position jitter is drawn on the client from the entity RNG, in the canonical order.
 */
public final class MiteR196EntityFxClientFX {
    /** EnumEntityFX ordinals used by bcw:1779-1797 (only the particle/sound branches are interpreted here). */
    public static final int STEAM_WITH_HISS = 0;
    public static final int SINGLE_STEAM_PARTICLE_WITH_HISS = 1;
    public static final int SUMMONED = 2;
    public static final int BURNED_UP_IN_LAVA = 3;
    public static final int SMOKE = 4;
    public static final int SMOKE_AND_STEAM = 5;
    public static final int SMOKE_AND_STEAM_WITH_HISS = 6;
    /** EnumEntityFX.splash：bcw:1817-1831 + nn.spawnSplashParticles:1372-1386（F-0495 入水溅水）。 */
    public static final int SPLASH = 10;

    public interface Sink {
        /** canonicalName is a R196 EnumParticle name: explode / smoke / largesmoke / bubble / splash. */
        void particle(String canonicalName, double x, double y, double z, double dx, double dy, double dz);

        void fizz(double x, double y, double z, float volume, float pitch);

        /**
         * bcw:1831 的水花音：{@code world.a(posX, center_pos_y, posZ, sound, volume, pitch, false)}。
         * 默认空实现，保持既有 Sink 实现可编译；客户端接线时可覆写。
         */
        default void splash(double x, double y, double z, float volume, float pitch, boolean blockSplash) { }
    }

    private static final Sink NO_SINK = new Sink() {
        @Override public void particle(String name, double x, double y, double z,
                double dx, double dy, double dz) { }

        @Override public void fizz(double x, double y, double z, float volume, float pitch) { }
    };

    private static Sink sink = NO_SINK;
    private static RandomSource handlerRandom;

    private MiteR196EntityFxClientFX() { }

    /** bcw:1781/1796 draw the fizz pitch from the packet-handler Random (bcw.e:41). */
    public static void installCanonicalSink(Sink canonicalSink, RandomSource clientHandlerRandom) {
        sink = canonicalSink == null ? NO_SINK : canonicalSink;
        handlerRandom = clientHandlerRandom;
    }

    public static boolean isSupported(int kind) {
        return kind == SPLASH || (kind >= STEAM_WITH_HISS && kind <= SMOKE_AND_STEAM_WITH_HISS);
    }

    /** bcw.handleEntityFX:1760-1797. The entity must already be resolved on the client level. */
    public static void receive(Level level, int kind, Entity entity) {
        if (level == null || entity == null || !level.isClientSide()) return;
        if (!isSupported(kind) || handlerRandom == null || sink == NO_SINK) return;
        // bcw:1765-1778: of.getFootPosY() returns this.v (of.java:2305-2307), center = foot + P/2.
        double posX = entity.getX();
        double footY = entity.getY();
        double posZ = entity.getZ();
        double centerY = footY + entity.getBbHeight() / 2.0F;
        switch (kind) {
            case STEAM_WITH_HISS -> {
                spawnParticles(entity, "explode", MiteFluidQuery.scanWater(MiteFluidQuery.skewWaterBox(entity.getBoundingBox()), entity, entity.level(), false) ? 10 : 5, 0.02F);
                sink.fizz(posX, centerY, posZ, 0.7F,
                        1.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.4F);
            }
            case SINGLE_STEAM_PARTICLE_WITH_HISS -> {
                spawnParticles(entity, "explode", 1, 0.02F);
                sink.fizz(posX, centerY, posZ, 0.4F,
                        1.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.4F);
            }
            case SUMMONED -> spawnParticles(entity, "explode", 10, 0.02F);
            case BURNED_UP_IN_LAVA -> {
                spawnParticles(entity, "smoke", 10, 0.02F);
                sink.fizz(posX, centerY, posZ, 0.4F, 2.0F + handlerRandom.nextFloat() * 0.4F);
            }
            case SMOKE -> spawnParticles(entity, "largesmoke", 10, 0.02F);
            case SMOKE_AND_STEAM, SMOKE_AND_STEAM_WITH_HISS -> {
                spawnParticles(entity, "largesmoke", 6, 0.02F);
                spawnParticles(entity, "explode", 6, 0.02F);
                if (kind == SMOKE_AND_STEAM_WITH_HISS) {
                    sink.fizz(posX, centerY, posZ, 0.5F,
                            2.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.8F);
                }
            }
            case SPLASH -> mite$splash(entity, posX, centerY, posZ);
            default -> { }
        }
    }

    /**
     * canonical {@code nn.spawnSplashParticles:1372-1386} + {@code bcw:1817-1831}。
     *
     * <pre>
     * float base = ls.c(this.E.b);                              // floor(boundingBox.minY)
     * for (i &lt; 1.0F + this.O * 20.0F; i++) {                   // O = 宽度
     *    float dx = (ab.nextFloat() * 2.0F - 1.0F) * this.O;
     *    float dz = (ab.nextFloat() * 2.0F - 1.0F) * this.O;
     *    spawnParticle(bubble, u + dx, base + 1.0F, w + dz, x, y - ab.nextFloat() * 0.2F, z);
     * }
     * for (i &lt; 1.0F + this.O * 20.0F; i++) {                   // 再来一遍 splash
     *    float dx = (ab.nextFloat() * 2.0F - 1.0F) * this.O;
     *    float dz = (ab.nextFloat() * 2.0F - 1.0F) * this.O;
     *    spawnParticle(splash, u + dx, base + 1.0F, w + dz, x, y, z);
     * }
     * // bcw:1819-1831
     * float volume = ls.a(x*x*0.2F + y*y + z*z*0.2F) * 0.2F;    // x,y,z = 运动矢量（R196 位置是 u,v,w）
     * if (volume &gt; 1.0F) volume = 1.0F;
     * if (entity instanceof ss (ItemEntity)) volume *= 0.5F;
     * else if (entity instanceof sr (EntityBoat)) volume *= 2.0F;
     * float pitch = 1.0F + (this.e.nextFloat() - this.e.nextFloat()) * 0.4F;
     * world.a(posX, center_pos_y, posZ, entity instanceof sr ? "imported.liquid.block_splash" : "liquid.splash", volume, pitch, false);
     * </pre>
     */
    private static void mite$splash(Entity entity, double posX, double centerY, double posZ) {
        var random = entity.getRandom();
        float width = (float) entity.getBbWidth();                       // O
        float baseY = (float) Math.floor(entity.getBoundingBox().minY);   // ls.c(E.b)
        var motion = entity.getDeltaMovement();                           // R196 x/y/z = 运动
        double px = entity.getX();
        double pz = entity.getZ();

        for (int i = 0; i < 1.0F + width * 20.0F; i++) {
            float dx = (random.nextFloat() * 2.0F - 1.0F) * width;
            float dz = (random.nextFloat() * 2.0F - 1.0F) * width;
            sink.particle("bubble", px + dx, baseY + 1.0D, pz + dz,
                    motion.x, motion.y - random.nextFloat() * 0.2D, motion.z);
        }

        for (int i = 0; i < 1.0F + width * 20.0F; i++) {
            float dx = (random.nextFloat() * 2.0F - 1.0F) * width;
            float dz = (random.nextFloat() * 2.0F - 1.0F) * width;
            sink.particle("splash", px + dx, baseY + 1.0D, pz + dz,
                    motion.x, motion.y, motion.z);
        }

        float volume = (float) (Math.sqrt(motion.x * motion.x * 0.2D + motion.y * motion.y
                + motion.z * motion.z * 0.2D) * 0.2F);
        if (volume > 1.0F) {
            volume = 1.0F;
        }

        boolean boat = entity instanceof net.minecraft.world.entity.vehicle.boat.Boat;
        if (entity instanceof net.minecraft.world.entity.item.ItemEntity) {
            volume *= 0.5F;                       // ss
        } else if (boat) {
            volume *= 2.0F;                       // sr
        }

        float pitch = 1.0F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.4F;
        sink.splash(posX, centerY, posZ, volume, pitch, boat);
    }

    /** nn.spawnParticles:654-688: per particle 3 gaussians (when random_motion > 0), then 3 nextFloat offsets. */
    private static void spawnParticles(Entity entity, String kind, int count, float randomMotion) {
        var random = entity.getRandom();
        double width = entity.getBbWidth();
        double height = entity.getBbHeight();
        double x = entity.getX();
        double footY = entity.getY();
        double z = entity.getZ();
        for (int i = 0; i < count; i++) {
            double dx = 0.0;
            double dy = 0.0;
            double dz = 0.0;
            if (randomMotion > 0.0F) {
                dx = random.nextGaussian() * randomMotion;
                dy = random.nextGaussian() * randomMotion;
                dz = random.nextGaussian() * randomMotion;
            }
            sink.particle(kind,
                    x + random.nextFloat() * width * 2.0F - width,
                    footY + random.nextFloat() * height,
                    z + random.nextFloat() * width * 2.0F - width,
                    dx, dy, dz);
        }
    }
}
