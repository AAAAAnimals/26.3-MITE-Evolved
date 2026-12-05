package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteMiningParticleProgress;
import com.mite.client.MiteAutoUseMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 atv:1045-1064: check before the held action and sample damage again after it. */
@Mixin(Minecraft.class)
public abstract class R196MiningParticleMixin {
    @Unique private final MiteMiningParticleProgress mite$particles = new MiteMiningParticleProgress();

    /** Release the previous held target before this tick processes a new right-click. */
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void mite$stopReleasedMiningBeforeUse(CallbackInfo ci) {
        Minecraft self = (Minecraft) (Object) this;
        if (self.player == null || self.gameMode == null || self.gui.screen() != null
                || self.options.keyAttack.isDown() || !self.gameMode.isDestroying()) {
            return;
        }

        if (MiteAutoUseMode.hasAutoHarvestBlock() && self.level != null && self.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && MiteAutoUseMode.matchesAutoHarvestBlock(self.level.getBlockState(hit.getBlockPos()),
                        ((com.mite.food.MiteFoodData) self.player.getFoodData()).mite$stats().hasFoodEnergy(), true,
                        self.player.isSleeping())) {
            return;
        }

        self.gameMode.stopDestroyBlock();
    }

    @WrapOperation(method = "continueAttack", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;continueDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"), require = 1)
    private boolean mite$heldMiningParticles(MultiPlayerGameMode mode, BlockPos pos, Direction face,
            Operation<Boolean> original) {
        Minecraft self = (Minecraft) (Object) this;
        float before = self.level.getBlockState(pos).getDestroyProgress(self.player, self.level, pos);
        boolean result = original.call(mode, pos, face);
        var after = self.level.getBlockState(pos);
        if (result && before > 0.0F && !after.isAir()
                && mite$particles.advance(after.getDestroyProgress(self.player, self.level, pos))) {
            self.level.addBreakingBlockEffects(pos, face, false);
        }
        return result;
    }

}
