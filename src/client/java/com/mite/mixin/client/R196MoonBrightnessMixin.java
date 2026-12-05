package com.mite.mixin.client;

import com.mite.content.MiteMoon;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-303（FS-TIME-08）：**月相影响客户端天空亮度**（canonical {@code bfe.h(float):571-580}）。
 *
 * <pre>
 * bfe.h(par1) —— 256 项 lightmap：
 *   float var5 = var2.t.h[var3 / 16] * (var2.b(1.0F) * 0.95F + 0.05F);   // 天光档位 × 环境亮度
 *   if (var2.isOverworld() &amp;&amp; var2.getMoonAscensionFactor() &gt; 0.0F) {
 *      float moon_factor = ls.a(var2.getMoonAscensionFactor(), 0.0F, 0.2F) * 5.0F;   // 0..1
 *      var5 = var5 * (1.0F - moon_factor) + var5 * moon_factor * var2.getMoonBrightness(par1, true);
 *   }
 *
 * abw.getMoonAscensionFactor:2316-2333（升月程度）
 *   tod = getAdjustedTimeOfDay()（= (worldTime % 24000 + 6000) % 24000）
 *   tod &lt;= 5000  → 1 - tod/5000
 *   tod &gt;= 19000 → (tod - 19000) / (24000 - 19000)
 *   否则           → 0
 *
 * abw.getMoonBrightness:2286-2306（含天气混合）
 *   血月 0.6 / 收获之月 1.0 / 蓝月 1.1 / 其它 = 月相档位×0.5 + 0.75（档位表 aei.a:2 = 1.0,0.75,0.5,0.25,0,0.25,0.5,0.75）
 *   若 include_weather 且 brightness &gt; 0.75：按降雨强度混合到 0.75
 * </pre>
 *
 * <p>主世界保留现有 skyFactor 月相入口；F-0263 末地另以 {@code MiteW10EndLightmap}
 * 逐式生成 256 个像素，通过独立帧数据交给 {@code R196W10EndLightmapMixin} 上传，绕过宿主 GPU 色曲线。
 * 双路 torch flicker 使用 R196 八次 Math.random 调用与浮点更新顺序。
 * <p><b>未编译、未游戏验证</b>。
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class R196MoonBrightnessMixin {
	/** canonical {@code aei.a:2}：月相档位亮度（0=满月 4=新月）。 */
	private static final float[] MITSE_MOON_PHASE_BRIGHTNESS = {1.0F, 0.75F, 0.5F, 0.25F, 0.0F, 0.25F, 0.5F, 0.75F};
    @org.spongepowered.asm.mixin.Shadow private boolean needsUpdate;
    @org.spongepowered.asm.mixin.Unique private float mite$torchD;
    @org.spongepowered.asm.mixin.Unique private float mite$torchE;
    @org.spongepowered.asm.mixin.Unique private float mite$torchF;
    @org.spongepowered.asm.mixin.Unique private float mite$torchG;

    /** bfe.f:553-565. The second random walk is retained although only d colors the lightmap. */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mite$r196TorchFlicker(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        // R196 release in_dev_mode=false (atv:33,195-201); /torch's suppression toggle is dev-only (bdi:216).
        mite$torchE = (float) (mite$torchE + (Math.random() - Math.random()) * Math.random() * Math.random());
        mite$torchG = (float) (mite$torchG + (Math.random() - Math.random()) * Math.random() * Math.random());
        mite$torchE = (float) (mite$torchE * 0.9);
        mite$torchG = (float) (mite$torchG * 0.9);
        mite$torchD = mite$torchD + (mite$torchE - mite$torchD) * 1.0F;
        mite$torchF = mite$torchF + (mite$torchG - mite$torchF) * 1.0F;
        if (minecraft.level.dimension() == Level.END) {
            needsUpdate = true;
            ci.cancel();
        }
    }

    @Inject(method = "extract", at = @At("TAIL"))
    private void mite$r196EndLightmap(LightmapRenderState state, float ignoredPartialTicks, CallbackInfo ci) {
        com.mite.client.MiteW10EndLightmapState bridge = (com.mite.client.MiteW10EndLightmapState) state;
        bridge.mite$r196EndPixels(null);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        boolean overworld = minecraft.level.dimension() == Level.OVERWORLD;
        boolean underworld = minecraft.level.dimension().equals(com.mite.content.MitePortalContract.UNDERWORLD_KEY);
        if (minecraft.level.dimension() != Level.END && !overworld && !underworld) return;
        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var nightVision = minecraft.player.getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
        float strength = 0.0F;
        if (nightVision != null) {
            strength = com.mite.client.MiteW10EndLightmap.nightVisionStrength(nightVision.getDuration(), partialTicks);
        }
        float gamma = minecraft.options.gamma().get().floatValue();
        if (overworld || underworld) {
            if (nightVision == null) return; // No change to the existing non-potion renderer.
            ClientLevel level = minecraft.level;
            float[] brightness = new float[16];
            for (int light = 0; light < 16; light++)
                brightness[light] = com.mite.content.W07R196Light.brightness(level, light);
            if (underworld) {
                // WorldProviderUnderworld:30-31 fixes the celestial angle at 0.5; abw.b:2177-2191 gives 0.2 sun.
                // No weather or special moon; actual terrain samples only the zero-skylight row.
                bridge.mite$r196EndPixels(com.mite.client.MiteOverworldNightVisionLightmap.pixels(
                        brightness, 0.2F, mite$torchD, 0.0F, 1.0F, false, 0.0F,
                        state.bossOverlayWorldDarkening, strength, gamma, 0, partialTicks));
                state.needsUpdate = true;
                return;
            }
            // abw.b(float):2177-2191; bfe samples this at 1.0F.
            float angle = com.mite.content.W07R196Light.celestialAngle(level, 1.0F);
            float darkness = 1.0F - (com.mite.content.MiteR196Math.cos(angle * (float) Math.PI * 2.0F) * 2.0F + 0.2F);
            if (darkness < 0.0F) darkness = 0.0F;
            if (darkness > 1.0F) darkness = 1.0F;
            float sun = 1.0F - darkness;
            sun = (float) (sun * (1.0 - level.getRainLevel(1.0F) * 5.0F / 16.0));
            sun = (float) (sun * (1.0 - level.getThunderLevel(1.0F) * 5.0F / 16.0));
            sun = sun * 0.8F + 0.2F;
            long time = level.getOverworldClockTime();
            int moonKind = MiteMoon.isBloodMoon(time, true) ? 1
                    : MiteMoon.isHarvestMoon(time, true) ? 2 : MiteMoon.isBlueMoon(time, true) ? 3 : 0;
            boolean lightning = ((ClientLevelSkyFlashAccessor) level).mite$skyFlashTime() > 0;
            bridge.mite$r196EndPixels(com.mite.client.MiteOverworldNightVisionLightmap.pixels(
                    brightness, sun, mite$torchD, mite$moonAscensionFactor(time),
                    mite$moonBrightness(level, time, partialTicks), lightning,
                    com.mite.client.MiteSkyColor.mite$rainStrengthForViewer(level, partialTicks),
                    state.bossOverlayWorldDarkening, strength, gamma, moonKind, partialTicks));
            state.needsUpdate = true;
            return;
        }
        // The End lightmap uses the actual client gamma option, as do the Overworld/Underworld branches.
        bridge.mite$r196EndPixels(com.mite.client.MiteW10EndLightmap.pixels(
                mite$torchD, nightVision != null, strength, gamma));
    }

	@Inject(method = "extract", at = @At("TAIL"))
	private void mite$r196MoonBrightness(LightmapRenderState renderState, float partialTicks, CallbackInfo ci) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;

		if (level == null || level.dimension() != Level.OVERWORLD) {
			return;
		}

		// canonical 的时间基是 MITE 总世界时间 ⇒ 端口统一用 getOverworldClockTime()（clock 总 ticks），
		// 不能用 getGameTime()（两套计数器在 FS-TIME-04 的门下会分叉）。
		long worldTime = level.getOverworldClockTime();
		float ascension = mite$moonAscensionFactor(worldTime);

		if (ascension <= 0.0F) {
			return;
		}

		float moonFactor = Mth.clamp(ascension, 0.0F, 0.2F) * 5.0F;
		float moonBrightness = mite$moonBrightness(level, worldTime, partialTicks);
		renderState.skyFactor = renderState.skyFactor * (1.0F - moonFactor)
				+ renderState.skyFactor * moonFactor * moonBrightness;
	}

	/** canonical {@code abw.getMoonAscensionFactor:2316-2333}。 */
	private static float mite$moonAscensionFactor(long worldTime) {
		int timeOfDay = (int) (((worldTime % 24000L) + 6000L) % 24000L); // abw.getAdjustedTimeOfDay:1667-1669

		if (timeOfDay <= 5000) {
			return 1.0F - (float) timeOfDay / 5000.0F;      // getTimeOfSunrise() = 5000
		}

		if (timeOfDay >= 19000) {
			return (float) (timeOfDay - 19000) / (24000 - 19000.0F); // getTimeOfSunset() = 19000
		}

		return 0.0F;
	}

	/** canonical {@code abw.getMoonBrightness:2286-2306}。 */
	private static float mite$moonBrightness(ClientLevel level, long worldTime, float partialTicks) {
		float brightness;

		if (MiteMoon.isBloodMoon(worldTime)) {
			brightness = 0.6F;
		} else if (MiteMoon.isHarvestMoon(worldTime)) {
			brightness = 1.0F;
		} else if (MiteMoon.isBlueMoon(worldTime)) {
			brightness = 1.1F;
		} else {
			brightness = MITSE_MOON_PHASE_BRIGHTNESS[MiteMoon.phase(worldTime)] * 0.5F + 0.75F;
		}

		if (brightness > 0.75F) {
			float rain = level.getRainLevel(partialTicks); // canonical this.i(partial_tick)

			if (rain > 0.0F) {
				brightness = brightness * (1.0F - rain) + 0.75F * rain;
			}
		}

		return brightness;
	}
}
