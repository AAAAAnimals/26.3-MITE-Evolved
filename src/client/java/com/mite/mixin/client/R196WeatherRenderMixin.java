package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mite.client.MitePrecipitationRender;
import com.mite.content.MiteWeather;
import com.mite.content.MiteWorldRng;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer.ColumnInstance;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.IdentityHashMap;
import java.util.Map;

/** Preserve fractional render tops until vertices/UVs, beyond the host's integer ColumnInstance. */
@Mixin(WeatherEffectRenderer.class)
public abstract class R196WeatherRenderMixin {
    @Unique private ClientLevel mite$weatherLevel;
    @Unique private final Map<ColumnInstance, Double> mite$renderBottoms = new IdentityHashMap<>();
    @Unique private final Map<ColumnInstance, float[]> mite$snowPhases = new IdentityHashMap<>();
    @Unique private int mite$lastPrecipitationType;
    @Unique private boolean mite$lowerSnowVertex;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void mite$captureWeatherLevel(ClientLevel level, float partialTick, Vec3 camera,
            WeatherRenderState state, CallbackInfo ci) {
        this.mite$weatherLevel = level;
        this.mite$renderBottoms.clear();
        this.mite$snowPhases.clear();
        if (level.getRainLevel(partialTick) > 0.0F) {
            var event = MiteWeather.eventAt(level, level.getGameTime());
            if (event != null) this.mite$lastPrecipitationType = event.type;
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mite$captureFractionalTops(ClientLevel level, float partialTick, Vec3 camera,
            WeatherRenderState state, CallbackInfo ci) {
        for (var column : state.snowColumns) {
            this.mite$renderBottoms.put(column,
                    MitePrecipitationRender.renderTop(level, column.x(), column.bottomY(), column.z()));
        }
    }

    @Inject(method = "createSnowColumnInstance", at = @At("HEAD"), cancellable = true)
    private void mite$canonicalSnowWind(RandomSource random, long gameTime, int x, int bottom, int top,
            int z, int light, float partialTick, CallbackInfoReturnable<ColumnInstance> cir) {
        var event = MiteWeather.eventAt(this.mite$weatherLevel, gameTime);
        int type = event == null ? this.mite$lastPrecipitationType : event.type;
        this.mite$lastPrecipitationType = type;
        if (type < 0 || type > 3) return;
        var table = MiteWorldRng.requireInitialized();
        int index = (z * 32 + x) & 32767;
        float time = MitePrecipitationRender.time(partialTick);
        int bright = LightCoordsUtil.pack((LightCoordsUtil.block(light) * 3 + 15) / 4,
                (LightCoordsUtil.sky(light) * 3 + 15) / 4);
        float phase = MitePrecipitationRender.snowPhase(partialTick);
        float vertical = MitePrecipitationRender.snowVertical(type, time, table, index);
        var column = new ColumnInstance(x, z, bottom, top,
                MitePrecipitationRender.snowU(type, time, table, index), phase + vertical, bright);
        this.mite$snowPhases.put(column, new float[]{phase, vertical});
        cir.setReturnValue(column);
    }

    @WrapOperation(method = "prepareInstances", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer mite$fractionalSnowVertex(VertexConsumer consumer, float x, float y, float z,
            Operation<VertexConsumer> original, @Local ColumnInstance column,
            @Local(argsOnly = true) Vec3 camera) {
        Double bottom = this.mite$renderBottoms.get(column);
        this.mite$lowerSnowVertex = y == (float) (column.bottomY() - camera.y);
        if (bottom != null && this.mite$lowerSnowVertex) {
            y = (float) (bottom - camera.y);
        }
        return original.call(consumer, x, y, z);
    }

    @WrapOperation(method = "prepareInstances", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setUv(FF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer mite$fractionalSnowUv(VertexConsumer consumer, float u, float v,
            Operation<VertexConsumer> original, @Local ColumnInstance column) {
        Double bottom = this.mite$renderBottoms.get(column);
        float[] phase = this.mite$snowPhases.get(column);
        if (bottom != null && phase != null) {
            // bfe:1333/1339 associates each V with that vertex's own Y, before the final float cast.
            v = this.mite$lowerSnowVertex ? (float) (bottom * .25 + phase[0] + phase[1])
                    : column.topY() * .25F + phase[0] + phase[1];
        } else if (bottom != null && v == column.bottomY() * .25F + column.vOffset()) {
            v = phase == null ? (float) (bottom * .25 + column.vOffset())
                    : (float) (bottom * .25 + phase[0] + phase[1]);
        }
        return original.call(consumer, u, v);
    }

    /** bfe.s is a renderer tick counter, independent of saved world time and weather cache. */
    @Mixin(GameRenderer.class)
    public static abstract class Clock {
        @Inject(method = "tick", at = @At("HEAD"))
        private void mite$advancePrecipitationClock(CallbackInfo ci) { MitePrecipitationRender.tick(); }
    }
}
