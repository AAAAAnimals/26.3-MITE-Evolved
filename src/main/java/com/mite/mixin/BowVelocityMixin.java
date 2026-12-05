package com.mite.mixin;

import net.minecraft.world.item.BowItem;
import org.spongepowered.asm.mixin.Mixin;

/**
 * wp:55 passes fraction*2 into uh; uh:141 multiplies by 1.5 before
 * uh:162-181 applies the bow-family multiplier and scatter. The host's
 * fraction*3 is the same base parameter. Keep this registered mixin empty;
 * the former 3-to-2 replacement omitted the constructor's factor 1.5.
 */
@Mixin(BowItem.class)
public class BowVelocityMixin {
}
