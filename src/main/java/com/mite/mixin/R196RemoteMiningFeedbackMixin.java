package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteMiningFeedback;
import com.mite.content.MiteMiningParticleProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** R196 ka:1118-1122: the miner plays locally; only other players hear the relay. */
@Mixin(ServerPlayerGameMode.class)
public abstract class R196RemoteMiningFeedbackMixin {
    @Shadow @Final protected ServerPlayer player;
    @Unique private final MiteMiningParticleProgress mite$particles = new MiteMiningParticleProgress();

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;levelEvent(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/core/BlockPos;I)V"), require = 1)
    private void mite$relayMiningFeedback(ServerLevel level, Entity except, int event, BlockPos pos, int face,
            Operation<Void> original) {
        if (event != 2019 && event != 2020) {
            original.call(level, except, event, pos, face);
            return;
        }
        var state = level.getBlockState(pos);
        if (state.isAir()) return;
        if (event == 2020) {
            var sound = MiteMiningFeedback.hitSound(state);
            level.playSound(this.player, pos, sound.event(), SoundSource.BLOCKS, sound.volume(), sound.pitch());
        }
        if (mite$particles.advance(state.getDestroyProgress(this.player, level, pos))) {
            original.call(level, this.player, 2019, pos, face);
        }
    }
}
