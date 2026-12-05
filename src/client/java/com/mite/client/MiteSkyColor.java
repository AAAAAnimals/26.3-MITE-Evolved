package com.mite.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * R196 sky colour, {@code abw.java:2194-2260} / {@code acq.java:150-161}.
 *
 * <p>The biome temperature is followed with a 0.005 per color-call slew
 * ({@code abw.java:2209-2222}), the base colour is the HSB
 * {@code (0.62222224 - t*0.05, 0.5 + t*0.1, 1.0)} of the slewed temperature
 * ({@code acq.java:150-161}), and the result is then scaled by the celestial
 * brightness and blended towards its luminance by the rain and thunder strength
 * ({@code abw.java:2224-2246}).
 */
public final class MiteSkyColor {
    private static final java.util.Map<ClientLevel, Float> TEMPERATURES = new java.util.WeakHashMap<>();

    private MiteSkyColor() {
    }

    public static boolean appliesTo(ClientLevel level, BlockPos pos) {
        return true; // abw.a(entity,partial): no biome namespace gate
    }

    public static int color(ClientLevel level, BlockPos pos, float partialTicks, float brightness) {
        Biome biome = level.getBiome(pos).value();
        float target = biome.getBaseTemperature();
        float slewedTemperature = TEMPERATURES.getOrDefault(level, Float.NaN);
        if (Float.isNaN(slewedTemperature)) {
            slewedTemperature = target;
        } else {
            float delta = target - slewedTemperature;
            if (delta < -0.005F) slewedTemperature -= 0.005F;
            else if (delta > 0.005F) slewedTemperature += 0.005F;
            else slewedTemperature = target;
        }
        TEMPERATURES.put(level, slewedTemperature);

        float t = Mth.clamp(slewedTemperature / 3.0F, -1.0F, 1.0F);
        int hsb = Mth.hsvToRgb(0.62222224F - t * 0.05F, 0.5F + t * 0.1F, 1.0F);
        float r = (hsb >> 16 & 0xFF) / 255.0F;
        float g = (hsb >> 8 & 0xFF) / 255.0F;
        float b = (hsb & 0xFF) / 255.0F;

        r *= brightness;
        g *= brightness;
        b *= brightness;

        float rain = level.getRainLevel(partialTicks);
        if (rain > 0.0F) {
            float luminance = (r * 0.3F + g * 0.59F + b * 0.11F) * 0.6F;
            float keep = 1.0F - rain * 0.75F;
            r = r * keep + luminance * (1.0F - keep);
            g = g * keep + luminance * (1.0F - keep);
            b = b * keep + luminance * (1.0F - keep);
        }

        // Level.getThunderLevel already includes rain, as R196 abw.h does.
        float thunder = level.getThunderLevel(partialTicks);
        if (thunder > 0.0F) {
            float luminance = (r * 0.3F + g * 0.59F + b * 0.11F) * 0.2F;
            float keep = 1.0F - thunder * 0.75F;
            r = r * keep + luminance * (1.0F - keep);
            g = g * keep + luminance * (1.0F - keep);
            b = b * keep + luminance * (1.0F - keep);
        }
        // F0-03: abw.a(nn,float):2249-2268 lightning flash, scaled by raining_strength_for_render_view_entity^4.
        int flash = ((com.mite.mixin.client.ClientLevelSkyFlashAccessor) level).mite$skyFlashTime();
        if (flash > 0 && !net.minecraft.client.Minecraft.getInstance().options.hideLightningFlash().get()) {
            float f = Math.min(flash - partialTicks, 1.0F) * 0.45F;
            float r0 = r, g0 = g, b0 = b;
            r = r * (1.0F - f) + 0.8F * f;
            g = g * (1.0F - f) + 0.8F * f;
            b = b * (1.0F - f) + 1.0F * f;
            // bdd.setRainStrengthForRenderViewEntity:197-243 (32-block falloff scan from the viewer).
            float viewerRain = mite$rainStrengthForViewer(level, partialTicks);
            float k = (float) Math.pow(viewerRain, 4.0);
            r = r * k + r0 * (1.0F - k);
            g = g * k + g0 * (1.0F - k);
            b = b * k + b0 * (1.0F - k);
        }
        return net.minecraft.util.ARGB.color((int) (r * 255.0F), (int) (g * 255.0F), (int) (b * 255.0F));
    }

    private static net.minecraft.client.multiplayer.ClientLevel mite$rainLevel;
    private static long mite$rainTick = Long.MIN_VALUE;
    private static float mite$rainPrev, mite$rainCur;

    /** bdd.setRainStrengthForRenderViewEntity:197-243, updated once per client tick (bdd:272), lerped like bdd.i(float). */
    public static float mite$rainStrengthForViewer(net.minecraft.client.multiplayer.ClientLevel level, float partialTicks) {
        long tick = level.getGameTime();
        if (mite$rainLevel != level || mite$rainTick != tick) {
            boolean first = mite$rainLevel != level;
            mite$rainLevel = level;
            mite$rainTick = tick;
            mite$rainPrev = first ? mite$computeRain(level) : mite$rainCur;
            mite$rainCur = first ? mite$rainPrev : mite$computeRain(level);
        }
        return mite$rainPrev + (mite$rainCur - mite$rainPrev) * partialTicks;
    }

    private static boolean mite$hasRainfall(net.minecraft.client.multiplayer.ClientLevel level, int x, int z) {
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, 64, z);
        int id = com.mite.content.MiteAgricultureClimate.biomeId(level, pos);
        if (id >= 0) return com.mite.content.MiteBiomeCatalog.get(id).rainfall > 0.0F;
        return level.getBiome(pos).value().hasPrecipitation();
    }

    private static float mite$computeRain(net.minecraft.client.multiplayer.ClientLevel level) {
        float n = level.getRainLevel(1.0F);
        if (n == 0.0F) return 0.0F;
        net.minecraft.world.entity.Entity viewer = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
        if (viewer == null) return n;
        int x = net.minecraft.util.Mth.floor(viewer.getX());
        int z = net.minecraft.util.Mth.floor(viewer.getZ());
        boolean bloodMoon = level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                && com.mite.content.MiteMoon.isBloodMoon(level.getOverworldClockTime());
        if (mite$hasRainfall(level, x, z) || bloodMoon) return n;
        double best = Double.MAX_VALUE;
        int fall = 32;
        for (int dx = -fall; dx <= fall; dx++) {
            for (int dz = -fall; dz <= fall; dz++) {
                if (level.hasChunk((x + dx) >> 4, (z + dz) >> 4) && mite$hasRainfall(level, x + dx, z + dz)) {
                    double ddx = x + dx + 0.5F - viewer.getX();
                    double ddz = z + dz + 0.5F - viewer.getZ();
                    double sq = ddx * ddx + ddz * ddz;
                    if (sq < best) best = sq;
                }
            }
        }
        best -= 0.5;
        if (best <= 0.0) return n;
        if (best >= fall * fall) return 0.0F;
        return Math.max(n * (1.0F - (float) Math.sqrt(best) / fall), 0.0F);
    }
}