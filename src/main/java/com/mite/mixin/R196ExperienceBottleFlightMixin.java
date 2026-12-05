package com.mite.mixin;

import com.mite.content.MiteEnchantments;
import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastCollision;
import com.mite.content.MiteRaycastPolicies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import org.spongepowered.asm.mixin.Mixin;

/** ut:15-43 and uq:152-176: impact precedes this tick's movement. */
@Mixin(ThrownExperienceBottle.class)
public abstract class R196ExperienceBottleFlightMixin implements MiteR196Projectile {
    @Override
    public MiteRaycastPolicies mite$r196ProjectilePolicies() {
        return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
    }

    @Override
    public float mite$r196Gravity() { return 0.07F; }

    @Override
    public boolean mite$onImpact(MiteRaycastCollision collision) {
        ThrownExperienceBottle self = (ThrownExperienceBottle)(Object)this;
        if (!(self.level() instanceof ServerLevel level)) return false;
        // The shared flight hook invokes this before host hitTargetOrDeflectSelf relocates.
        double x = self.getX(), y = self.getY(), z = self.getZ();
        level.levelEvent(2002, new BlockPos((int)Math.round(x), (int)Math.round(y), (int)Math.round(z)), 0);
        int remaining = MiteEnchantments.experienceCost(2);
        if (com.mite.content.MiteExperienceOrbDrops.awardLargeIfNeeded(level, new net.minecraft.world.phys.Vec3(x, y, z), net.minecraft.world.phys.Vec3.ZERO, remaining)) {
            self.discard();
            return true;
        }
        while (remaining > 0) {
            int value = ExperienceOrb.getExperienceValue(remaining);
            remaining -= value;
            level.addFreshEntity(new ExperienceOrb(level, x, y, z, value));
        }
        self.discard();
        return true;
    }
}
