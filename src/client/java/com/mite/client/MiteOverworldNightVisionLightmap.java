package com.mite.client;

/** Exact Overworld night-vision branch of R196 bfe.h:570-708; gamma follows the client option.
 * Normal non-potion rendering and the existing End lightmap are unchanged.
 * Inputs retain the canonical sun/weather/moon/torch/boss order, not host GPU tint.
 */
public final class MiteOverworldNightVisionLightmap {
    private MiteOverworldNightVisionLightmap() { }
    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
    public static int[] pixels(float[] brightness, float sunBrightness, float torchFlicker,
            float moonAscension, float moonBrightness, boolean lightning, float viewerRain,
            float bossDarkening, float nightVisionStrength, float gamma, int moonKind, float partialTicks) {
        int[] pixels = new int[256];
for (int var3 = 0; var3 < 256; var3++) {
            float skylight_brightness = var3 / 16 / 15.0F;
            float blocklight_brightness = var3 % 16 / 15.0F;
            float var4 = sunBrightness * 0.95F + 0.05F;
            float var5 = brightness[var3 / 16] * var4;
            float var6 = brightness[var3 % 16] * (torchFlicker * 0.1F + 1.5F);
            if (true && moonAscension > 0.0F) {
               float moon_factor = clamp(moonAscension, 0.0F, 0.2F) * 5.0F;
               var5 = var5 * (1.0F - moon_factor) + var5 * moon_factor * moonBrightness;
            }

            if (lightning) {
               float distance_factor = (float)Math.pow(viewerRain, 4.0);
               var5 = brightness[var3 / 16] * distance_factor + var5 * (1.0F - distance_factor);
            }

            float var7 = var5 * (sunBrightness * 0.65F + 0.35F);
            float var8 = var5 * (sunBrightness * 0.65F + 0.35F);
            float var11 = var6 * ((var6 * 0.6F + 0.4F) * 0.6F + 0.4F);
            float var12 = var6 * (var6 * var6 * 0.6F + 0.4F);
            float var13 = var7 + var6;
            float var14 = var8 + var11;
            float var15 = var5 + var12;
            var13 = var13 * 0.96F + 0.03F;
            var14 = var14 * 0.96F + 0.03F;
            var15 = var15 * 0.96F + 0.03F;
            if (bossDarkening > 0.0F) {
               float var16 = bossDarkening + (bossDarkening - bossDarkening) * partialTicks;
               var13 = var13 * (1.0F - var16) + var13 * 0.7F * var16;
               var14 = var14 * (1.0F - var16) + var14 * 0.6F * var16;
               var15 = var15 * (1.0F - var16) + var15 * 0.6F * var16;
            }



            if (true) {
               float var16 = nightVisionStrength;
               float var17 = 1.0F / var13;
               if (var17 > 1.0F / var14) {
                  var17 = 1.0F / var14;
               }

               if (var17 > 1.0F / var15) {
                  var17 = 1.0F / var15;
               }

               var13 = var13 * (1.0F - var16) + var13 * var17 * var16;
               var14 = var14 * (1.0F - var16) + var14 * var17 * var16;
               var15 = var15 * (1.0F - var16) + var15 * var17 * var16;
            }

            if (var13 > 1.0F) {
               var13 = 1.0F;
            }

            if (var14 > 1.0F) {
               var14 = 1.0F;
            }

            if (var15 > 1.0F) {
               var15 = 1.0F;
            }

            float var16 = gamma;
            float var17 = 1.0F - var13;
            float var18 = 1.0F - var14;
            float var19 = 1.0F - var15;
            var17 = 1.0F - var17 * var17 * var17 * var17;
            var18 = 1.0F - var18 * var18 * var18 * var18;
            var19 = 1.0F - var19 * var19 * var19 * var19;
            var13 = var13 * (1.0F - var16) + var17 * var16;
            var14 = var14 * (1.0F - var16) + var18 * var16;
            var15 = var15 * (1.0F - var16) + var19 * var16;
            var13 = var13 * 0.96F + 0.03F;
            var14 = var14 * 0.96F + 0.03F;
            var15 = var15 * 0.96F + 0.03F;
            if (moonKind == 1) {
               float blocklight_attenuation = clamp(1.0F - blocklight_brightness * 2.0F, 0.0F, 1.0F);
               var13 *= 1.0F + 1.0F * clamp(moonAscension, 0.0F, 0.2F) * 5.0F * skylight_brightness * blocklight_attenuation;
               var14 *= 1.0F + 0.4F * clamp(moonAscension, 0.0F, 0.2F) * 5.0F * skylight_brightness * blocklight_attenuation;
            } else if (moonKind == 2) {
               float blocklight_attenuation = clamp(1.0F - blocklight_brightness * 2.0F, 0.0F, 1.0F);
               var13 *= 1.0F + 0.6F * clamp(moonAscension, 0.0F, 0.2F) * 4.0F * skylight_brightness * blocklight_attenuation;
               var14 *= 1.0F + 0.4F * clamp(moonAscension, 0.0F, 0.2F) * 4.0F * skylight_brightness * blocklight_attenuation;
               var15 *= 1.0F - 0.2F * clamp(moonAscension, 0.0F, 0.2F) * 4.0F * skylight_brightness * blocklight_attenuation;
            } else if (moonKind == 3) {
               float blocklight_attenuation = clamp(1.0F - blocklight_brightness * 2.0F, 0.0F, 1.0F);
               var15 *= 1.0F + 0.5F * clamp(moonAscension, 0.0F, 0.2F) * 2.5F * skylight_brightness * blocklight_attenuation;
               var14 *= 1.0F + 0.2F * clamp(moonAscension, 0.0F, 0.2F) * 2.5F * skylight_brightness * blocklight_attenuation;
            }

            if (var13 > 1.0F) {
               var13 = 1.0F;
            }

            if (var14 > 1.0F) {
               var14 = 1.0F;
            }

            if (var15 > 1.0F) {
               var15 = 1.0F;
            }

            if (var13 < 0.0F) {
               var13 = 0.0F;
            }

            if (var14 < 0.0F) {
               var14 = 0.0F;
            }

            if (var15 < 0.0F) {
               var15 = 0.0F;
            }

            if (var3 == 0) {
               float min = 0.062F;
               if (var13 < min) {
                  var13 = min;
               }

               if (var14 < min) {
                  var14 = min;
               }

               if (var15 < min) {
                  var15 = min;
               }
            }

            short var20 = 255;
            int var21 = (int)(var13 * 255.0F);
            int var22 = (int)(var14 * 255.0F);
            int var23 = (int)(var15 * 255.0F);
            pixels[var3] = var20 << 24 | var21 << 16 | var22 << 8 | var23;
         }
        return pixels;
    }
}
