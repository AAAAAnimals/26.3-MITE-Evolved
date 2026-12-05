package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBlocks;
import com.mite.content.MiteFallingPhysics;
import com.mite.content.MiteUnderminable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R196 {@code BlockFalling}：世界生成期的 {@code fallInstantly} 走逐格瞬间下落
 * （BlockFalling.java:38-50）；另外沙砾可以撞掉/压碎“非实心”方块（BlockFalling.java:77-81、
 * sr.java:59-77），现代 {@code FallingBlock.isFree} 不含这一类。
 */
@Mixin(FallingBlock.class)
public abstract class R196FallingBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mite$r196FallingTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        BlockPos belowPos = pos.below();
        BlockState below = level.getBlockState(belowPos);
        if (!FallingBlock.isFree(below) && MiteFallingPhysics.isDislodgeable(level, belowPos, below)) {
            MiteFallingPhysics.crush(level, belowPos);
            below = level.getBlockState(belowPos);
        }
        boolean canFall = FallingBlock.isFree(below) && pos.getY() >= level.getMinY();
        if (!canFall) {
            return;
        }
        if (MiteFallingPhysics.isInstant() && MiteFallingPhysics.instantFall(level, pos, state)) {
            ci.cancel();
        }
    }
    // BlockFalling:52-60: only the falling-entity branch schedules undermining above.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/item/FallingBlockEntity;fall(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/entity/item/FallingBlockEntity;"))
    private FallingBlockEntity mite$undermineAboveFallingSediment(Level level, BlockPos pos, BlockState state,
            Operation<FallingBlockEntity> original) {
        FallingBlockEntity entity = original.call(level, pos, state);
        if (level instanceof ServerLevel server
                && (state.is(Blocks.SAND) || state.is(Blocks.GRAVEL) || state.is(MiteBlocks.NETHER_GRAVEL))) {
            MiteUnderminable.scheduleUndermine(server, pos.above());
        }
        return entity;
    }
}
