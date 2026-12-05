package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteDimensionTimesData;
import com.mite.content.W07R196Light;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** abw.I / aei.a: each dimension's sky uses the same age as sleep, weather and spawning. */
@Mixin(EnvironmentAttributeSystem.class)
public abstract class R196EnvironmentClockMixin {
    @Inject(method = "addDynamicLayers", at = @At("TAIL"))
    private static void mite$canonicalSkyAngle(EnvironmentAttributeSystem.Builder builder,
            Level level, CallbackInfo ci) {
        if (!level.dimension().equals(Level.OVERWORLD)) return;
        ClockInstance clock = level.clockManager().getInstance(level.registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_CLOCK)
                .getOrThrow(WorldClocks.OVERWORLD));
        builder.addTimeBasedLayer(EnvironmentAttributes.SUN_ANGLE,
                (base, cacheTick) -> W07R196Light.celestialAngle(level, clock.partialTick()) * 360.0F);
        builder.addTimeBasedLayer(EnvironmentAttributes.MOON_ANGLE,
                (base, cacheTick) -> W07R196Light.celestialAngle(level, clock.partialTick()) * 360.0F + 180.0F);
    }

    @ModifyExpressionValue(method = "addDynamicLayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;clockManager()Lnet/minecraft/world/clock/ClockManager;"))
    private static ClockManager mite$dimensionTimeline(ClockManager host,
            EnvironmentAttributeSystem.Builder builder, Level level) {
        if (MiteDimensionTimesData.index(level.dimension()) < 0) return host;
        return clock -> {
            ClockInstance original = host.getInstance(clock);
            if (!clock.is(WorldClocks.OVERWORLD)) return original;
            return new ClockInstance() {
                @Override public long totalTicks() { return level.getGameTime(); }
                @Override public float partialTick() { return original.partialTick(); }
                @Override public float rate() { return original.rate(); }
                @Override public boolean isPaused() { return original.isPaused(); }
            };
        };
    }
}
