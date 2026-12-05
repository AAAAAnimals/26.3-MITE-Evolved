package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.UseRemainder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** ud.convertOneItem:816-823: an exhausted vessel merges into existing stacks first. */
@Mixin(ItemStack.class)
public abstract class R196UseRemainderMergeMixin {
    @WrapOperation(method = "applyAfterUseComponentSideEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/component/UseRemainder;convertIntoRemainder(Lnet/minecraft/world/item/ItemStack;IZLnet/minecraft/world/item/component/UseRemainder$OnExtraCreatedRemainder;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mite$mergeLastRemainder(UseRemainder remainder, ItemStack used, int before,
            boolean infinite, UseRemainder.OnExtraCreatedRemainder extra, Operation<ItemStack> original,
            LivingEntity user, ItemStack stackBeforeUsing) {
        ItemStack result = original.call(remainder, used, before, infinite, extra);
        if (!infinite && used.isEmpty() && !result.isEmpty() && user instanceof ServerPlayer player) {
            int capacity = 0;
            // ud.canCompletelyMergeWithExistingItemStacks: no empty slots count toward this test.
            for (int i = 0; i < 36; i++) {
                ItemStack existing = player.getInventory().getItem(i);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, result)) {
                    capacity += Math.max(0, existing.getMaxStackSize() - existing.getCount());
                }
            }
            if (capacity >= result.getCount()) {
                for (int i = 0; i < 36 && !result.isEmpty(); i++) {
                    ItemStack existing = player.getInventory().getItem(i);
                    if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, result)) {
                        int moved = Math.min(result.getCount(), Math.max(0, existing.getMaxStackSize() - existing.getCount()));
                        existing.grow(moved);
                        result.shrink(moved);
                    }
                }
                player.getInventory().setChanged();
                return ItemStack.EMPTY;
            }
        }
        return result;
    }
}
