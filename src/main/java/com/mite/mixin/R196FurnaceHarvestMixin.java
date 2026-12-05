package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 uf:872-874 makes every furnace portable, giving positive mining strength
 * without a tool. jw:139,158-163 uses that strength for harvest eligibility;
 * aok:38-39,43-68 drops the idle furnace, including when the broken one is lit.
 * The host's extra pickaxe-only harvest gate must not discard this drop.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class R196FurnaceHarvestMixin {
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;hasCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean mite$r196HarvestEligibility(ServerPlayer player, BlockState state,
            Operation<Boolean> original) {
        // uf:859-893, jw:139,158-163. Keep the exception list explicit: neither
        // portable ownership rules nor any unrelated host tool gates change here.
        return state.getBlock() instanceof FurnaceBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock
                || state.is(Blocks.DISPENSER) || state.is(Blocks.DROPPER) // any/aoa, BlockDirectionalWithTileEntity:27-30
                || state.is(Blocks.HOPPER) || state.is(Blocks.ENCHANTING_TABLE) // aot/aoc, amw:29-32
                || state.is(Blocks.ANVIL) || state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL) // amv:143-146
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.COAL_BLOCK) // aqm:4-8; aqz:200, akc:102
                || state.is(com.mite.content.MiteBlocks.INFESTED_NETHERRACK)
                || state.is(com.mite.content.MiteBlocks.INFESTED_COPPERSPINE) // aqs:6-11,121-128
                || original.call(player, state);
    }
}
