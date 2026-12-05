package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** bfe.g/uf.inBed: bed rendering must not switch with the consciousness fade. */
@Mixin(LevelExtractor.class)
public abstract class R196BedRenderMixin {
    @WrapOperation(method = {"extractVisibleEntities", "extractPlayerState"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"))
    private boolean mite$physicalBedRender(LivingEntity entity, Operation<Boolean> original) {
        return entity instanceof Player ? entity.getSleepingPos().isPresent() : original.call(entity);
    }
}
