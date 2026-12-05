package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.Blocks;

/** qs.a/c/d/e, including cached target and start/continue lifecycle. */
public final class MiteW10CreeperSwellGoal extends SwellGoal {
    private final Creeper creeper;
    private LivingEntity cachedTarget;

    public MiteW10CreeperSwellGoal(Creeper creeper) {
        super(creeper);
        this.creeper = creeper;
    }

    private boolean cactus() {
        return ((MiteW10CreeperCactusState) creeper).mite$cactusDamageTimer() > 0
                && net.minecraft.core.BlockPos.betweenClosedStream(creeper.blockPosition().offset(-1, -1, -1),
                        creeper.blockPosition().offset(1, 1, 1))
                        .anyMatch(p -> creeper.level().getBlockState(p).is(Blocks.CACTUS));
    }

    @Override public boolean canUse() {
        if (creeper.getSwellDir() > 0 || cactus()) return true;
        LivingEntity target = creeper.getTarget();
        if (target == null) return false;
        float limit = creeper.getNavigation().isDone() ? 16.0F
                : (creeper.getHealth() / creeper.getMaxHealth() < 1.0F ? 9.0F : 4.5F);
        if (creeper instanceof MiteInfernalCreeper) limit *= 2.0F;
        return creeper.distanceToSqr(target) < limit;
    }

    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public void start() {
        creeper.getNavigation().stop();
        cachedTarget = creeper.getTarget();
    }
    @Override public void stop() { cachedTarget = null; }

    @Override public void tick() {
        if (cactus()) { creeper.setSwellDir(1); return; }
        if (cachedTarget != null && creeper.level() instanceof ServerLevel level) {
            float fraction = net.minecraft.util.Mth.clamp(creeper.getHealth() / creeper.getMaxHealth(), 0.4F, 1.0F);
            float limit = (creeper instanceof MiteInfernalCreeper ? 36.0F : 16.0F) / fraction;
            for (var player : level.players()) {
                if (player.getHealth() > 0.0F && creeper.distanceToSqr(player) <= limit
                        && (MiteRaycast.canEntityBeSeenFrom(level, player, creeper.getX(),
                                creeper.getY() + creeper.getBbHeight() / 4.0F, creeper.getZ(), limit, false)
                            || MiteRaycast.canEntityBeSeenFrom(level, player, creeper.getX(),
                                creeper.getEyeY(), creeper.getZ(), limit, false))) {
                    creeper.setSwellDir(1);
                    return;
                }
            }
        }
        creeper.setSwellDir(-1);
    }
}
