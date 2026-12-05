package com.mite.content;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.phys.Vec3;

/** qn:17-110, tr:5: fixed interval 60 (frenzy truncates to 40), range squared 900. */
public final class MiteR196SkeletonRangedGoal extends Goal {
    private final AbstractSkeleton mob;
    private LivingEntity target;
    private int attackTime = -1;
    private int seeTime;
    private int drawTime;

    public MiteR196SkeletonRangedGoal(AbstractSkeleton mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }
    @Override public boolean canUse() {
        LivingEntity next = this.mob.getTarget();
        if (next == null) return false;
        this.target = next;
        return true;
    }
    @Override public boolean canContinueToUse() { return this.canUse() || !this.mob.getNavigation().isDone(); }
    @Override public void start() {
        super.start();
        // AbstractSkeletonRenderer#getArmPose requires the vanilla ranged-goal aggressive flag
        // before it emits BOW_AND_ARROW; this goal replaces RangedBowAttackGoal, so preserve it.
        this.mob.setAggressive(true);
    }
    @Override public void stop() {
        this.mob.setAggressive(false);
        this.target = null;
        this.seeTime = 0;
        this.attackTime = -1;
        this.drawTime = 0;
        if (this.mob.isUsingItem()) this.mob.stopUsingItem();
    }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    private boolean clear(Vec3 end) {
        // qn:60 supplies null originator: piercing leaf chance never draws RNG.
        return MiteRaycast.performVsBlocks(this.mob.level(), this.mob.getEyePosition(), end,
                MiteRaycastPolicies.FOR_PIERCING_PROJECTILE, null) == null;
    }
    @Override public void tick() {
        if (this.target == null) return;
        double distanceSq = this.mob.distanceToSqr(this.target.getX(), this.target.getBoundingBox().minY, this.target.getZ());
        boolean visible = this.clear(this.target.getEyePosition());
        if (!visible) visible = this.clear(new Vec3(this.target.getX(),
                this.target.getY() + this.target.getBbHeight() * 0.25F, this.target.getZ()));
        if (visible) ++this.seeTime; else this.seeTime = 0;
        if (distanceSq <= 900.0F && this.seeTime >= 20) this.mob.getNavigation().stop();
        else this.mob.getNavigation().moveTo(this.target, 1.0);
        this.mob.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
        // AI-U15（2026-11-11）：qn.java:81-109 逐行 —— 无拉弓过程，倒计时 d 归 0 即瞬发；
        // 距离/视线不满足时直接 return（d 停在 0，下一 tick --d<0 → :104 重置为 h）。
        if (--this.attackTime == 0) {
            if (distanceSq > 900.0F || !visible) return; // qn.java:82-84（j = 15²×4 = 900）
            float strength = (float) Math.sqrt(distanceSq) / 15.0F; // qn.java:86 ls.a(var1)/i
            if (strength < 0.1F) strength = 0.1F;                  // :88-90
            if (strength > 1.0F) strength = 1.0F;                  // :92-94
            if (MiteAiWorld.isAirOrPassableBlock(this.mob.level(), net.minecraft.util.Mth.floor(this.mob.getX()),
                    net.minecraft.util.Mth.floor(this.mob.getEyeY()), net.minecraft.util.Mth.floor(this.mob.getZ()), true)) {
                this.mob.performRangedAttack(this.target, strength); // :96-98
            }
            this.attackTime = this.interval();                     // :100-103
        } else if (this.attackTime < 0) {
            this.attackTime = this.interval();                     // :104-108
        }
    }
    private int interval() { return MiteFrenzy.isFrenzied(this.mob) ? (int) (60 * 0.67F) : 60; }
}
