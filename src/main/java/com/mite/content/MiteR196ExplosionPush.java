package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ordinary runtime contract for the explosion push delegate shared by mixins.
 * A mixin implementation class must never be loaded as a runtime call owner.
 * This interface only carries the existing abr:179-184 / abg:155-162 delegate;
 * the calculation, arguments, ordering and random consumption stay unchanged.
 */
public interface MiteR196ExplosionPush {
    void mite$r196ExplosionPush(Entity entity, Vec3 knockback);
}
