package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Canonical oa:12-23,34-37,258-270. Only interface adaptation differs. */
@Mixin(ExperienceOrb.class)
public abstract class R196ExperienceOrbInitializationMixin extends Entity {
    @org.spongepowered.asm.mixin.Shadow private int age;
    protected R196ExperienceOrbInitializationMixin(EntityType<?> type, Level level) { super(type, level); }

    @Override public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(0.25F, 0.25F).withEyeHeight(0.125F);
    }
    @Override public boolean fireImmune() { return true; }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
    private void mite$dimensions(EntityType<?> type, Level level, CallbackInfo ci) { refreshDimensions(); }

    @Redirect(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float mite$noModernYaw(RandomSource random) { return 0.0F; }

    @Redirect(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextDouble()D"))
    private double mite$noModernMotionDraw(RandomSource random) { return 0.0; }

    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)V", at = @At("RETURN"))
    private void mite$motion(Level level, Vec3 pos, Vec3 roughly, int value, CallbackInfo ci) {
        setPos(pos); // oa:16: no modern rough-direction offset or constructor push-out.
        if (com.mite.content.MitePlayerDeathExperience.isAwardingDeathXp()) age = -18000;
        if (!level.isClientSide()) setDeltaMovement(
            (float)(Math.random() * 0.2F - 0.1F) * 2.0F,
            (float)(Math.random() * 0.2) * 2.0F,
            (float)(Math.random() * 0.2F - 0.1F) * 2.0F);
    }

    @Inject(method = "unstuckIfPossible", at = @At("HEAD"), cancellable = true)
    private void mite$noEarlyRelocation(double distance, CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mite$firstClientPhysics(CallbackInfo ci) {
        if (level().isClientSide()) firstTick = false; // oa:67-68 executes physics on first client tick too.
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void mite$fireLava(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                || source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) cir.setReturnValue(false);
    }
}
