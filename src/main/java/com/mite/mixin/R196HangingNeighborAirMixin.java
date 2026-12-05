package com.mite.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 xz.onItemRightClick / RaycastCollision.isNeighborAirBlock: AIR before edit or construction. */
@Mixin(HangingEntityItem.class)
public abstract class R196HangingNeighborAirMixin {
    @Inject(
            method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1
    )
    private void mite$r196HangingNeighborAir(UseOnContext context,
            CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack stack = context.getItemInHand();
        if (context.getPlayer() != null && context.getClickedFace().getAxis().isHorizontal()
                && (stack.is(Items.ITEM_FRAME) || stack.is(Items.PAINTING))
                && !stack.has(DataComponents.ENTITY_DATA) && !stack.has(DataComponents.PAINTING_VARIANT)
                && !context.getLevel().isEmptyBlock(context.getClickedPos().relative(context.getClickedFace()))) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
