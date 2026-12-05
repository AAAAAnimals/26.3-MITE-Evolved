package com.mite.content;

import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Mob;

/** Marker for the exact tw.a(of):251-266 infection callback; never used by curing. */
@FunctionalInterface
public interface R196InfectionCallback<T extends Mob> extends ConversionParams.AfterConversion<T> {
}
