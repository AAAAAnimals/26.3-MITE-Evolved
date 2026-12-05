package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PlainSignBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 aqj inherits aqz's inactive click; initial placement editing remains independent. */
@Mixin(SignBlock.class)
public abstract class R196SignInteractionMixin {
    @Inject(
        method = "useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
        at = @At("HEAD"), cancellable = true, require = 1, allow = 1
    )
    private void mite$r196SignInteraction(ItemStack itemStack, BlockState state, Level level,
                                         BlockPos pos, Player player, InteractionHand hand,
                                         BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        if (state.getBlock() instanceof PlainSignBlock
            && (itemStack.isEmpty() || itemStack.getItem() instanceof DyeItem)) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}
