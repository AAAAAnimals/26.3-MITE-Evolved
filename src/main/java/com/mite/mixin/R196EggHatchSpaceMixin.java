package com.mite.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A424: canonical ur.onImpact:26-30 places every hatch at the egg position and calls
 * abw.d:1939-1963 without a free-space search. Skip the host's entire adjustment call:
 * changing only its return value would retain the position mutation on successful searches.
 * The surrounding host hatch RNG, count, nullable creation, age, variant and add sequence remain.
 * This fixes the space gate only; the host's hard-coded -24000 age is not a fidelity claim.
 */
@Mixin(ThrownEgg.class)
public abstract class R196EggHatchSpaceMixin {
    @Redirect(
            method = "onHit(Lnet/minecraft/world/phys/HitResult;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/animal/chicken/Chicken;fudgePositionAfterSizeChange(Lnet/minecraft/world/entity/EntityDimensions;)Z"),
            require = 1, allow = 1)
    private boolean mite$r196EggHatchWithoutSpaceGate(Chicken chicken, EntityDimensions previousDimensions) {
        return true;
    }
}
