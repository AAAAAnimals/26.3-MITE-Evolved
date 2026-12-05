package com.mite.mixin;

import com.mite.content.MiteWorldRandomSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.RandomSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** R196 abw:33 world.s carrier; seed factory count/order stays Level's original. */
@Mixin(Level.class)
public abstract class R196WorldRandomMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;create()Lnet/minecraft/util/RandomSource;"), require = 1)
    private static RandomSource mite$r196WorldRandom() {
        // Exactly the same single seed request as RandomSource.create():14-15.
        // Keep soundSeedGenerator/createThreadSafe and randValue/coordinate LCG untouched.
        return new MiteWorldRandomSource(RandomSupport.generateUniqueSeed());
    }
}
