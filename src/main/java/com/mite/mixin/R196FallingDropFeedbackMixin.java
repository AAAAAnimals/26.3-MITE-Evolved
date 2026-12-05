package com.mite.mixin;

import java.util.List;

import com.mite.content.MiteFallingCrush;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

/** A-331: observe one real loot result for the scoped sr:70 positive-drop sound gate, without rolling again. */
@Mixin(Block.class)
public abstract class R196FallingDropFeedbackMixin {
    // Wrap the actual return, including other mixins' cancellable HEAD results.
    @WrapMethod(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)Ljava/util/List;")
    private static List<ItemStack> mite$r196FallingDropFeedback(BlockState state, ServerLevel level, BlockPos pos,
            BlockEntity blockEntity, Operation<List<ItemStack>> original) {
        List<ItemStack> drops = original.call(state, level, pos, blockEntity);
        MiteFallingCrush.observeDrops(state, level, pos, drops);
        return drops;
    }
}
