package com.mite.mixin;

import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** vj:38-47: the ghast's configured explosion strength is projectile state. */
@Mixin(LargeFireball.class)
public interface R196GhastFireballDataAccessor {
    @Accessor("explosionPower") void mite$setExplosionPower(int power);
}
