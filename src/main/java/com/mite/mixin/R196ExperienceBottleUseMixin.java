package com.mite.mixin;

import com.mite.content.MiteR196ItemRandom;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** xr:18-29, uq:29-61: server-only item stream, original sound and no shoot game-event. */
@Mixin(ExperienceBottleItem.class)
public abstract class R196ExperienceBottleUseMixin {
    @Unique private static final SoundEvent mite$bow = SoundEvent.createVariableRangeEvent(
        Identifier.fromNamespaceAndPath("mite_w06", "random.bow"));

    @Inject(method="use", at=@At("HEAD"), cancellable=true)
    private void mite$use(Level world, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (world instanceof ServerLevel level) {
            var stack = player.getItemInHand(hand);
            var thrownStack = stack.copyWithCount(1);
            // A-171：canonical uf:2579-2580 在「手持物已变化 && 非创造模式 && 未抑制统计」时
            // `this.a(la.E[before.d], 1)`，即消耗后 +1 次 ITEM_USED。端口在 use HEAD 直接返回
            // （下面 cir.setReturnValue），宿主 ExperienceBottleItem:38 的 awardStat 永远不执行 ⇒ 在此补记。
            if (!player.getAbilities().instabuild) {
                var usedItem = stack.getItem();
                stack.shrink(1);
                player.awardStat(Stats.ITEM_USED.get(usedItem));
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), mite$bow, SoundSource.NEUTRAL,
                0.5F, 0.4F / (MiteR196ItemRandom.RANDOM.nextFloat() * 0.4F + 0.8F));
            var projectile = new ThrownExperienceBottle(level, player, thrownStack);
            // uq:34-36: ls.b is cosine, ls.a is sine (not the audit's translated labels).
            float yawDegrees = player.getYRot();
            float pitchDegrees = player.getXRot();
            double yaw = yawDegrees / 180.0F * (float)Math.PI;
            double pitch = pitchDegrees / 180.0F * (float)Math.PI;
            projectile.setPos(player.getX() - Math.cos(yaw) * 0.16F,
                player.getY() + player.getEyeHeight() - 0.1F, player.getZ() - Math.sin(yaw) * 0.16F);

            // uq:43-58: wander scales with the thrower's XP level and doubles while suspended in liquid.
            int experienceLevel = player.experienceLevel;
            float wander = experienceLevel < 0
                ? 5.0F + experienceLevel * -0.5F
                : (float)(0.5 + 4.5 / Math.pow(0.8 + (experienceLevel + 1) / 5.0, 2.0));
            if (mite$isSuspendedInLiquid(player, level)) wander *= 2.0F;

            // uq:39-41 with ut:19-25 overrides: seed vector, x/z from pitch, y from pitch + d() where d() = -20.
            double vx = -Math.sin(yaw) * Math.cos(pitch);
            double vz = Math.cos(yaw) * Math.cos(pitch);
            double vy = -Math.sin((pitchDegrees - 20.0F) / 180.0F * (float)Math.PI);

            // uq:83-97: normalise, add one Gaussian per axis, then scale by c() = 0.7F (ut:19-21).
            double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
            vx /= length;
            vy /= length;
            vz /= length;
            // uq:89-91：抖动取自投掷物自身的每实体随机源（`this.ab`，nn:54/104），不是世界随机。
            var random = projectile.getRandom();
            vx = (vx + random.nextGaussian() * 0.0075F * wander) * 0.7F;
            vy = (vy + random.nextGaussian() * 0.0075F * wander) * 0.7F;
            vz = (vz + random.nextGaussian() * 0.0075F * wander) * 0.7F;

            // uq:94-98: velocity is written directly; the thrower's own movement is never inherited (A-163).
            projectile.setDeltaMovement(vx, vy, vz);
            projectile.setYRot((float)(Math.atan2(vx, vz) * 180.0 / Math.PI));
            projectile.setXRot((float)(Math.atan2(vy, Math.sqrt(vx * vx + vz * vz)) * 180.0 / Math.PI));
            level.addFreshEntity(projectile);
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }

    /** nn:2688-2694: riding or in no liquid blocks doubling; otherwise a liquid with nothing resting within 0.2. */
    @Unique private static boolean mite$isSuspendedInLiquid(Player player, Level level) {
        if (player.isPassenger() || !(player.isInWater() || player.isInLava())) return false;
        return level.getBlockCollisions(player, player.getBoundingBox().move(0.0, -0.2, 0.0))
            .iterator().hasNext() == false;
    }
}
