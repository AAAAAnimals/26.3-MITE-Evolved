package com.mite.client;

/** R196 aei.a():57-69 and bfe.h(float):575,588-708, for dimension 1. */
public final class MiteW10EndLightmap {
    private static final float[] BRIGHTNESS = new float[16];
    private static final float[] SIN = new float[65536];
    static {
        // ls:321-325; modern Mth.sin accepts double and uses a different table/index expression.
        for (int index = 0; index < 65536; index++) {
            SIN[index] = (float) Math.sin(index * Math.PI * 2.0 / 65536.0);
        }
        for (int light = 0; light <= 15; light++) {
            float inverted = 1.0F - light / 15.0F;
            BRIGHTNESS[light] = (1.0F - inverted) / (inverted * 3.0F + 1.0F) * (1.0F - 0.0F) + 0.0F;
            if (light > 0 && light < 15) {
                float extraDropOff = 0.001F * (15 - light);
                if (extraDropOff > 0.0F) BRIGHTNESS[light] = BRIGHTNESS[light] - extraDropOff;
            }
        }
    }

    private MiteW10EndLightmap() { }

    public static float nightVisionStrength(int duration, float partialTicks) {
        if (duration > 200) return 1.0F;
        float angle = (duration - partialTicks) * (float) Math.PI * 0.2F;
        return 0.7F + SIN[(int) (angle * 10430.378F) & 65535] * 0.3F;
    }

    public static int[] pixels(float torchFlicker, boolean nightVision, float nightVisionStrength, float gamma) {
        int[] pixels = new int[256];
        for (int index = 0; index < 256; index++) {
            float block = BRIGHTNESS[index % 16] * (torchFlicker * 0.1F + 1.5F);
            float greenBlock = block * ((block * 0.6F + 0.4F) * 0.6F + 0.4F);
            float blueBlock = block * (block * block * 0.6F + 0.4F);
            // bfe:603-607 overwrites sky, boss darkening and the earlier .96/.03 transform.
            float red = 0.22F + block * 0.75F;
            float green = 0.28F + greenBlock * 0.75F;
            float blue = 0.25F + blueBlock * 0.75F;
            if (nightVision) {
                float reciprocal = 1.0F / red;
                if (reciprocal > 1.0F / green) reciprocal = 1.0F / green;
                if (reciprocal > 1.0F / blue) reciprocal = 1.0F / blue;
                red = red * (1.0F - nightVisionStrength) + red * reciprocal * nightVisionStrength;
                green = green * (1.0F - nightVisionStrength) + green * reciprocal * nightVisionStrength;
                blue = blue * (1.0F - nightVisionStrength) + blue * reciprocal * nightVisionStrength;
            }
            if (red > 1.0F) red = 1.0F;
            if (green > 1.0F) green = 1.0F;
            if (blue > 1.0F) blue = 1.0F;
            float redInverted = 1.0F - red;
            float greenInverted = 1.0F - green;
            float blueInverted = 1.0F - blue;
            redInverted = 1.0F - redInverted * redInverted * redInverted * redInverted;
            greenInverted = 1.0F - greenInverted * greenInverted * greenInverted * greenInverted;
            blueInverted = 1.0F - blueInverted * blueInverted * blueInverted * blueInverted;
            red = red * (1.0F - gamma) + redInverted * gamma;
            green = green * (1.0F - gamma) + greenInverted * gamma;
            blue = blue * (1.0F - gamma) + blueInverted * gamma;
            red = red * 0.96F + 0.03F;
            green = green * 0.96F + 0.03F;
            blue = blue * 0.96F + 0.03F;
            // abw.updateMoonFlags:6686-6703 populates the night flags only for the Overworld.
            if (red > 1.0F) red = 1.0F;
            if (green > 1.0F) green = 1.0F;
            if (blue > 1.0F) blue = 1.0F;
            if (red < 0.0F) red = 0.0F;
            if (green < 0.0F) green = 0.0F;
            if (blue < 0.0F) blue = 0.0F;
            if (index == 0) {
                float minimum = 0.062F;
                if (red < minimum) red = minimum;
                if (green < minimum) green = minimum;
                if (blue < minimum) blue = minimum;
            }
            int r = (int) (red * 255.0F);
            int g = (int) (green * 255.0F);
            int b = (int) (blue * 255.0F);
            pixels[index] = 255 << 24 | r << 16 | g << 8 | b;
        }
        return pixels;
    }
}
