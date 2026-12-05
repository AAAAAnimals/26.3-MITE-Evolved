package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteR196RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** sm:179 / of.f:2301: foot Y plus 4.0F * 0.85F, i.e. canonical eye height. */
@Mixin(WitherBoss.class)
public abstract class R196WitherExplosionCenterMixin {
    /** sm.c:68-97: replace the host chase before velocity is used for both movement and yaw. */
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 mite$r196DirectFlight(Vec3 previous, double hostX, double hostY, double hostZ, Operation<Vec3> original) {
        WitherBoss self = (WitherBoss) (Object) this;
        double x = previous.x, y = previous.y * 0.6F, z = previous.z;
        int targetId = self.getAlternativeTarget(0);
        if (!self.level().isClientSide() && targetId > 0) {
            var target = self.level().getEntity(targetId);
            if (target != null) {
                if (self.getY() < target.getY() || !self.isPowered() && self.getY() < target.getY() + 5.0) {
                    if (y < 0.0) y = 0.0;
                    y += (0.5 - y) * 0.6F;
                }
                double dx = target.getX() - self.getX(), dz = target.getZ() - self.getZ();
                double square = dx * dx + dz * dz;
                if (square > 9.0) {
                    double distance = (float) Math.sqrt(square);
                    x += (dx / distance * 0.5 - x) * 0.6F;
                    z += (dz / distance * 0.5 - z) * 0.6F;
                }
            }
        }
        return new Vec3(x, y, z);
    }

    // Only disable the host chase gate. Alternative targets used by the heads remain untouched.
    @Redirect(method = "aiStep", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;getAlternativeTarget(I)I"))
    private int mite$skipHostDirectFlight(WitherBoss self, int head) {
        return 0;
    }

    @WrapOperation(method = "registerGoals", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;addGoal(ILnet/minecraft/world/entity/ai/goal/Goal;)V"))
    private void mite$r196CenterHeadGoal(GoalSelector selector, int priority, Goal goal, Operation<Void> original) {
        // sm:19 uses qn; its cooldown is recomputed at qn:100-108, not at registration.
        if (priority == 2 && goal instanceof RangedAttackGoal) {
            goal = new MiteR196RangedAttackGoal<>((WitherBoss) (Object) this, 1.0, 40, 20.0F);
        }
        original.call(selector, priority, goal);
    }

    @Redirect(method = "customServerAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;getEyeY()D"))
    private double mite$r196ExplosionY(WitherBoss self) { return self.getY() + (double) (4.0F * 0.85F); }
}
