package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** of.getExperienceValue:2521, tv:347, tn:178: no modern equipment bonus or RNG. */
@Mixin(Mob.class)
public abstract class R196WitchAndPigmanExperienceMixin {
    @Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
    private void mite$r196FixedExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof Witch) cir.setReturnValue(20);
        else if ((Object) this instanceof ZombifiedPiglin) cir.setReturnValue(15);
        else if ((Object) this instanceof com.mite.content.MiteEarthElemental
                || (Object) this instanceof com.mite.content.MiteFireElemental) cir.setReturnValue(15);
        else if ((Object) this instanceof net.minecraft.world.entity.animal.golem.IronGolem) cir.setReturnValue(20);
    }
}
