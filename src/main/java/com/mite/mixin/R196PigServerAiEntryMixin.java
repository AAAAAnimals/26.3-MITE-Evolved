package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteCarrotOnAStickItem;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A501: of:2071-2076 / og:768-777 run the pig's selector on the server.
 * Restore only the AI-entry query hidden by the modern player's client authority.
 * Keep the later travel query, movement authority, NoAi and all goal arbitration intact.
 */
@Mixin(LivingEntity.class)
public abstract class R196PigServerAiEntryMixin {
    @ModifyExpressionValue(method = "aiStep()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isEffectiveAi()Z", ordinal = 0),
            require = 1, allow = 1)
    private boolean mite$r196PigServerAiEntry(boolean original) {
        if (original) return true;
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) return false;
        if (!(self instanceof Pig pig) || pig.getType() != EntityTypes.PIG || pig.isNoAi()) return false;
        if (!(pig.getControllingPassenger() instanceof Player player)) return false;
        return player.getMainHandItem().getItem() instanceof MiteCarrotOnAStickItem;
    }
}
