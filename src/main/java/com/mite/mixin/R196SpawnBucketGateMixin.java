package com.mite.mixin;

import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Registration placeholder; the hostile inner loop owns the per-chunk bucket gate.
 *
 * <p>Canonical {@code aci:140-143} evaluates the ICE RNG and 48-block player RNG
 * before the live bucket-cap check, then tests the spawn material. That order is
 * implemented together in {@link NaturalSpawnerMixin}; an independent cancellable
 * HEAD injector here could skip those preceding draws depending on injector order.
 * The inner loop reads the cached rate decision without drawing a second time.
 * This does not claim that the full canonical outer spawning loop is complete.
 */
@Mixin(NaturalSpawner.class)
public class R196SpawnBucketGateMixin {
}
