package com.mite.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** tj:104-114 / uj:62-92: prediction uses shooter RNG; spread uses projectile RNG. */
@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$GhastShootFireballGoal")
public abstract class R196GhastFireballAimMixin {
    @Shadow @Final private Ghast ghast;
    @Unique private Vec3 mite$spawn;

    @Redirect(method = "tick", at = @At(value = "NEW",
            target = "net/minecraft/world/entity/projectile/hurtingprojectile/LargeFireball"))
    private LargeFireball mite$r196Aim(Level level, LivingEntity owner, Vec3 ignoredDirection, int power) {
        LivingEntity target = this.ghast.getTarget();
        Vec3 origin = new Vec3(owner.getX(), owner.getY() + owner.getBbHeight() * 0.5F, owner.getZ());
        Vec3 center = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5F, target.getZ());
        float lead = (float) Math.pow(origin.distanceToSqr(center), 0.44);
        lead *= 0.5F + owner.getRandom().nextFloat();
        // tj:108-109 getPredictedPosX/Z（nn.java:3100-3121：玩家用 last_received_motion，服务端 deltaMovement 不可靠）。
        Vec3 aim = new Vec3(com.mite.content.MiteLastReceivedMotion.predictedPosX(target, lead), center.y,
                com.mite.content.MiteLastReceivedMotion.predictedPosZ(target, lead));
        // The owner-taking host constructor consumes three Gaussian draws in the existing flight mixin.
        // uj:62-92 instead consumes only the following six projectile floats.
        LargeFireball shot = new LargeFireball(net.minecraft.world.entity.EntityTypes.FIREBALL, level);
        shot.setOwner(owner);
        ((R196GhastFireballDataAccessor) shot).mite$setExplosionPower(power);
        // uj.setTarget measures from projectile center (initial height 1), not its foot.
        Vec3 trajectory = aim.subtract(origin.add(0.0, 0.5F, 0.0));
        double x = trajectory.x * (1.0F + (shot.getRandom().nextFloat() - shot.getRandom().nextFloat()) * 0.1F);
        double y = trajectory.y * (1.0F + (shot.getRandom().nextFloat() - shot.getRandom().nextFloat()) * 0.1F);
        double z = trajectory.z * (1.0F + (shot.getRandom().nextFloat() - shot.getRandom().nextFloat()) * 0.1F);
        // atc.a:50-52 uses ls.a(double), a float sqrt widened to double, and its own 1e-4 gate.
        double magnitude = (float) Math.sqrt(x * x + y * y + z * z);
        Vec3 direction = magnitude < 1.0E-4 ? Vec3.ZERO : new Vec3(x / magnitude, y / magnitude, z / magnitude);
        this.mite$spawn = origin.add(direction.scale(4.0F));
        ((com.mite.content.MiteR196Projectile) shot).mite$setR196Acceleration(direction.scale(0.1));
        shot.setDeltaMovement(Vec3.ZERO);
        return shot;
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/hurtingprojectile/LargeFireball;setPos(DDD)V"))
    private void mite$r196Spawn(LargeFireball shot, double x, double y, double z) {
        shot.setPos(this.mite$spawn);
    }
}
