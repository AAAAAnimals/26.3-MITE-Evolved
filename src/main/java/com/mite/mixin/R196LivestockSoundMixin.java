package com.mite.mixin;

import com.mite.content.MiteSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 rq:99-116, rr:53-74, ry:69-85, rz:160-177: one legacy sound family per animal. */
@Mixin({Chicken.class, AbstractCow.class, Pig.class, Sheep.class})
public abstract class R196LivestockSoundMixin {
    @Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
    private void mite$ambient(CallbackInfoReturnable<SoundEvent> cir) {
        Object self = this;
        cir.setReturnValue(self instanceof Chicken ? MiteSounds.MOB_CHICKEN_SAY
                : self instanceof AbstractCow ? MiteSounds.MOB_COW_SAY
                : self instanceof Pig ? MiteSounds.MOB_PIG_SAY : MiteSounds.MOB_SHEEP_SAY);
    }

    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void mite$hurt(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
        Object self = this;
        cir.setReturnValue(self instanceof Chicken ? MiteSounds.MOB_CHICKEN_HURT
                : self instanceof AbstractCow ? MiteSounds.MOB_COW_HURT
                : self instanceof Pig ? MiteSounds.MOB_PIG_SAY : MiteSounds.MOB_SHEEP_SAY);
    }

    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void mite$death(CallbackInfoReturnable<SoundEvent> cir) {
        Object self = this;
        cir.setReturnValue(self instanceof Chicken ? MiteSounds.MOB_CHICKEN_HURT
                : self instanceof AbstractCow ? MiteSounds.MOB_COW_HURT
                : self instanceof Pig ? MiteSounds.MOB_PIG_DEATH : MiteSounds.MOB_SHEEP_SAY);
    }

    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void mite$step(BlockPos pos, BlockState state, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        SoundEvent sound = self instanceof Chicken ? MiteSounds.MOB_CHICKEN_STEP
                : self instanceof AbstractCow ? MiteSounds.MOB_COW_STEP
                : self instanceof Pig ? MiteSounds.MOB_PIG_STEP : MiteSounds.MOB_SHEEP_STEP;
        // of:2456-2458 multiplies per-sound volume/pitch; rr:74 gives cow steps volume 0.8.
        self.playSound(sound, self instanceof AbstractCow ? 0.12F : 0.15F, self.getVoicePitch());
        ci.cancel();
    }
}
