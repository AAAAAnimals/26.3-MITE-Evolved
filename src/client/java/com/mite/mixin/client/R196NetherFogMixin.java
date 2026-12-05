package com.mite.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import com.mite.client.MiteClientFogState;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 下界雾：颜色 + 距离（{@code aej.java:12-14,47-49}、{@code bfe.java:1784-1800}）。
 *
 * <pre>
 * aej.java:12-14   getFogColor → (0.2F, 0.03F, 0.03F)，与日相/时间无关
 * aej.java:47-49   doesXZShowFog(x,y,z) = y &lt; 128        ← 决定“密封雾”是否覆盖默认距离
 * bfe.java:1784-1790  GL_EXP2；`par1 &lt; 0`（下界维度）⇒ 起 0.0F、止 var6 * 0.8F
 * bfe.java:1797-1800  doesXZShowFog 为真 ⇒ **覆盖**为 起 var6 * 0.05F、止 min(var6, 192.0F) * 0.5F
 * var6 = this.r（视距）；下界 WorldProvider.getWorldHasVoidFog() 为假 ⇒ 不参与 var6 的收缩计算
 * </pre>
 *
 * <p>Float 颜色绕过现代 8bit 量化。
 *
 * <p><b>未承载（登记，需上层决定）</b>：{@code bfe.java:1674-1686} 的“眼内介质”雾用 GL_EXP 密度
 * （水下 0.1；水下+水息 0.05；水下+水下呼吸附魔 0.1-0.03*等级；岩浆 2.0），而 26.3 的
 * {@code FogData.java:5-13} 只有**线性** start/end（着色器 {@code FogRenderer.java:202} 只吃线性参数），
 * 无 EXP 密度通道 ⇒ 这三支无法逐值等价；{@code bfe.java:1671-1672} 的 NV_fog_distance 扩展现代亦无对应。
 */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class R196NetherFogMixin {
    @Inject(method = "getBaseColor", at = @At("HEAD"), cancellable = true)
    private void mite$netherColor(ClientLevel level, Camera camera, int renderDistance, float partialTicks,
                                 CallbackInfoReturnable<Vector3fc> cir) {
        // Snapshot is written at FogRenderer.setupFog HEAD (R196FogStateCaptureMixin) before colour (FogRenderer.java:184).
        if (MiteClientFogState.dimension().equals(Level.NETHER)) cir.setReturnValue(new Vector3f(0.2F, 0.03F, 0.03F));
    }

    @Inject(method = "setupFog", at = @At("HEAD"), cancellable = true)
    private void mite$netherDistance(FogData fog, Camera camera, ClientLevel level, float far,
                                    DeltaTracker delta, CallbackInfo ci) {
        if (!MiteClientFogState.dimension().equals(Level.NETHER)) {
            mite$r196OverworldFog(fog, camera, level, delta);
            ci.cancel();
            return;
        }
        float renderDistanceBlocks = MiteClientFogState.renderDistanceBlocks();
        // aej uses the viewer eye block, not a third-person camera's block position.
        if (MiteClientFogState.doesXzShowFog()) {
            // bfe:1797-1800：doesXZShowFog 为真 ⇒ 在默认距离之后**覆盖**。
            fog.environmentalStart = renderDistanceBlocks * 0.05F;
            fog.environmentalEnd = Math.min(renderDistanceBlocks, 192.0F) * 0.5F;
            fog.skyEnd = fog.environmentalEnd;
        } else {
            // bfe:1785-1787：`par1 < 0`（下界）默认 起 0.0F、止 var6 * 0.8F。
            fog.environmentalStart = 0.0F;
            fog.environmentalEnd = renderDistanceBlocks * 0.8F;
            fog.skyEnd = renderDistanceBlocks * 0.8F;
        }
        fog.cloudEnd = fog.environmentalEnd;
        ci.cancel();
    }

    @org.spongepowered.asm.mixin.Unique private static float mite$skylightForFog = -1.0F;
    @org.spongepowered.asm.mixin.Unique private static long mite$lastFogNanos;

    /**
     * F0-01: canonical bfe.a(int,float):1687-1800 atmospheric branch for par1 >= 0.
     * var6 = view distance; overworld (aei.d void-fog provider) caps by smoothed eye skylight and height
     * (1691-1728, min 24); underworld var6 = 128 (1778-1779); start var6*0.25, end var6 (1787-1789);
     * End aek.doesXZShowFog=true -> start var6*0.05, end min(var6,192)*0.5 (1797-1800).
     * Fog posts (1724-1726) and day>7 morning fog events (1731-1770) now ported below (seed via MiteWorldClockPayload). Old note: fog posts (1724-1726)
     * and day>7 morning fog events (1731-1770) — recorded as residual in the audit list.
     */
    @org.spongepowered.asm.mixin.Unique
    private static void mite$r196OverworldFog(FogData fog, Camera camera, ClientLevel level, DeltaTracker delta) {
        float var6 = MiteClientFogState.renderDistanceBlocks();
        net.minecraft.resources.ResourceKey<Level> dim = MiteClientFogState.dimension();
        net.minecraft.world.entity.Entity viewer = camera.entity();
        if (dim.equals(Level.OVERWORLD) && viewer != null) {
            net.minecraft.core.BlockPos eye = net.minecraft.core.BlockPos.containing(viewer.getX(), viewer.getEyeY(), viewer.getZ());
            int sky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, eye);
            long now = System.nanoTime();
            float seconds = mite$lastFogNanos == 0L ? 1.0F : Math.max((now - mite$lastFogNanos) / 1.0E9F, 0.0F);
            mite$lastFogNanos = now;
            if (mite$skylightForFog < 0.0F) mite$skylightForFog = sky;
            float d = Math.abs(sky - mite$skylightForFog);
            float maxChange = !(d < 12.0F) && eye.getY() >= 0 ? d : 0.6F * seconds; // 0.6F / effective_fps per frame
            mite$skylightForFog += Math.signum(sky - mite$skylightForFog) * Math.min(d, maxChange);
            float pt = delta.getGameTimeDeltaPartialTick(false);
            double y = net.minecraft.util.Mth.lerp(pt, viewer.yo, viewer.getY());
            double var10 = mite$skylightForFog / 16.0 + (y + 4.0) / 20.0;
            if (var10 < 0.0) var10 = 0.0;
            double power = 1.0 + (16.0 - y) / 2.0;
            if (power > 1.0) var10 = Math.pow(var10, power);
            float var9 = 100.0F * (float) var10;
            if (var9 < 5.0F) var9 = 5.0F;
            if (var6 > var9) var6 = var9;
            float r = MiteClientFogState.renderDistanceBlocks();
            if (var6 < r) {
                var6 = (float) (var6 / Math.max(Math.sqrt(mite$proximityToNearestFogPost(level, viewer)), 0.01F)); // bfe:1724-1726
            }
            if (var6 < 24.0F) var6 = 24.0F;
            if (var6 > 96.0F) var6 = mite$morningFog(level, viewer, var6); // bfe:1732-1770 (overworld only)
            if (var6 > MiteClientFogState.renderDistanceBlocks()) var6 = MiteClientFogState.renderDistanceBlocks();
        } else if (dim.equals(com.mite.content.MitePortalContract.UNDERWORLD_KEY)) {
            var6 = 128.0F;
        }
        fog.environmentalStart = var6 * 0.25F;
        fog.environmentalEnd = var6;
        if (dim.equals(Level.END)) {
            fog.environmentalStart = var6 * 0.05F;
            fog.environmentalEnd = Math.min(var6, 192.0F) * 0.5F;
        }
        fog.skyEnd = fog.environmentalEnd;
        fog.cloudEnd = fog.environmentalEnd;
    }

    @org.spongepowered.asm.mixin.Unique private static final com.mite.content.MiteFogPostField mite$fogPostField = new com.mite.content.MiteFogPostField();
    @org.spongepowered.asm.mixin.Unique private static Object mite$fogPostWorld;
    @org.spongepowered.asm.mixin.Unique private static final java.util.Random mite$fogEventRandom = new java.util.Random();
    @org.spongepowered.asm.mixin.Unique private static Object mite$foggyWorld;
    @org.spongepowered.asm.mixin.Unique private static long mite$foggyTick = Long.MIN_VALUE;
    @org.spongepowered.asm.mixin.Unique private static double mite$foggyPosX = Double.NaN, mite$foggyPosZ = Double.NaN;
    @org.spongepowered.asm.mixin.Unique private static double mite$foggyDistance;
    @org.spongepowered.asm.mixin.Unique private static int mite$foggyCacheX = Integer.MIN_VALUE, mite$foggyCacheZ = Integer.MIN_VALUE;
    @org.spongepowered.asm.mixin.Unique private static Object mite$foggyCacheWorld;
    @org.spongepowered.asm.mixin.Unique private static final boolean[] mite$foggyGrid = new boolean[65 * 65];
    @org.spongepowered.asm.mixin.Unique private static boolean mite$foggyAny;

    /** bfe.generateFogPostFieldIfRequired:1508-1545 + getProximityToNearestFogPost:1547-1561. */
    @org.spongepowered.asm.mixin.Unique
    private static float mite$proximityToNearestFogPost(ClientLevel level, net.minecraft.world.entity.Entity viewer) {
        int vcx = net.minecraft.util.Mth.floor(viewer.getX()) >> 4;
        int vcz = net.minecraft.util.Mth.floor(viewer.getZ()) >> 4;
        if (mite$fogPostWorld != level) {
            mite$fogPostWorld = level;
            mite$fogPostField.invalidate();
        }
        return mite$fogPostField.update(vcx, vcz, com.mite.content.MiteWeather.clientHashedSeed)
                .isEmpty() ? 0.0F : mite$fogPostField.proximity(viewer.getX(), viewer.getZ());
    }

    /** bfe:1731-1770 morning/dusk fog events (overworld, day > 7). */
    @org.spongepowered.asm.mixin.Unique
    private static float mite$morningFog(ClientLevel level, net.minecraft.world.entity.Entity viewer, float var6) {
        long total = level.getGameTime();
        int shiftedDay = (int) ((total - 12000L + 6000L) / 24000L) + 1; // abw.getDayOfWorld:5214
        if (shiftedDay <= 7) return var6;
        mite$fogEventRandom.setSeed(shiftedDay * 365024131 * com.mite.content.MiteWeather.getClientWorldCreationTime() * 672784657L);
        mite$fogEventRandom.nextInt();
        if (mite$fogEventRandom.nextInt(7) != 0) return var6;
        float maxStrength = 96.0F + mite$fogEventRandom.nextFloat() * (var6 - 96.0F) * 0.75F;
        long fromMidnight = com.mite.world.map.MiteMappingConfig.adjustedTimeOfDay(level);
        boolean dusk = false;
        if (fromMidnight > 12000L) {
            fromMidnight = 24000L - fromMidnight;
            dusk = true;
        }
        float dayFactor = net.minecraft.util.Mth.clamp((float) (8000L - fromMidnight) / (dusk ? 4000.0F : 2000.0F), 0.0F, 1.0F);
        if (dayFactor <= 0.0F) return var6;
        if (mite$foggyWorld != level || mite$foggyTick != total) {
            boolean moved = mite$foggyWorld != level || mite$foggyPosX != viewer.getX() || mite$foggyPosZ != viewer.getZ();
            if (moved) {
                mite$foggyDistance = mite$distanceToFoggyBiome(level, viewer.getX(), viewer.getZ());
                mite$foggyPosX = viewer.getX();
                mite$foggyPosZ = viewer.getZ();
            }
            mite$foggyWorld = level;
            mite$foggyTick = total;
        }
        float distFactor = Math.max(1.0F - (float) (mite$foggyDistance / 32.0), 0.0F);
        float f = dayFactor * distFactor;
        if (f > 0.0F) {
            float strength = maxStrength * f + var6 * (1.0F - f);
            if (var6 > strength) var6 = strength;
        }
        return var6;
    }

    /** acq.G > 0 && !isFreezing (F <= 0.15). */
    @org.spongepowered.asm.mixin.Unique
    private static boolean mite$canBeFoggy(ClientLevel level, int x, int z) {
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, 64, z);
        int id = com.mite.content.MiteAgricultureClimate.biomeId(level, pos);
        if (id >= 0) {
            com.mite.content.MiteBiomeCatalog.Entry e = com.mite.content.MiteBiomeCatalog.get(id);
            return e.rainfall > 0.0F && !(e.temperature <= 0.15F);
        }
        net.minecraft.world.level.biome.Biome b = level.getBiome(pos).value();
        return b.hasPrecipitation() && b.getBaseTemperature() > 0.15F;
    }

    /** bfe.getDistanceToNearestBiomeThatCanBeFoggy:1563-1630 (65x65 grid cached per block). */
    @org.spongepowered.asm.mixin.Unique
    private static double mite$distanceToFoggyBiome(ClientLevel level, double px, double pz) {
        int x = net.minecraft.util.Mth.floor(px);
        int z = net.minecraft.util.Mth.floor(pz);
        if (mite$canBeFoggy(level, x, z)) {
            mite$foggyCacheWorld = level;
            double dx = x + 0.5 - px, dz = z + 0.5 - pz;
            return Math.max(Math.sqrt(dx * dx + dz * dz) - 0.7071, 0.0);
        }
        boolean found = false;
        double best = 0.0;
        int index = -1;
        boolean cached = mite$foggyCacheWorld == level && mite$foggyCacheX == x && mite$foggyCacheZ == z;
        if (cached && !mite$foggyAny) return 10000.0;
        if (!cached) {
            mite$foggyCacheX = x;
            mite$foggyCacheZ = z;
            mite$foggyCacheWorld = level;
        }
        for (int dx = -32; dx <= 32; dx++) {
            for (int dz = -32; dz <= 32; dz++) {
                index++;
                boolean foggy;
                if (cached) {
                    foggy = mite$foggyGrid[index];
                } else {
                    foggy = level.hasChunk((x + dx) >> 4, (z + dz) >> 4) && mite$canBeFoggy(level, x + dx, z + dz);
                    mite$foggyGrid[index] = foggy;
                }
                if (foggy) {
                    double ddx = x + dx + 0.5F - px;
                    double ddz = z + dz + 0.5F - pz;
                    double sq = ddx * ddx + ddz * ddz;
                    if (!found || sq < best) {
                        found = true;
                        best = sq;
                    }
                }
            }
        }
        if (!cached) mite$foggyAny = found;
        return found ? Math.max(Math.sqrt(best) - 0.7071, 0.0) : 10000.0;
    }
}