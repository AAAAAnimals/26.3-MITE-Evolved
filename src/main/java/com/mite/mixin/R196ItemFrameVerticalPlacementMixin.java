package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemFrameItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 xz.onItemRightClick requires EnumFace.isSide before creating an ordinary frame. */
@Mixin(ItemFrameItem.class)
public abstract class R196ItemFrameVerticalPlacementMixin {
    @Inject(
            method = "mayPlace(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Direction;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1
    )
    private void mite$r196ItemFrameSideOnly(Player player, Direction direction, ItemStack itemStack,
            BlockPos blockPos, CallbackInfoReturnable<Boolean> cir) {
        if (itemStack.is(Items.ITEM_FRAME) && direction.getAxis().isVertical()) {
            cir.setReturnValue(false);
        }
    }
}
