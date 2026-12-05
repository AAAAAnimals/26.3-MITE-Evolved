package com.mite.mixin;

import com.mite.content.MiteW10CraftingSlotState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only base Slot methods implement we; subtype overrides that omit super remain untouched. */
@Mixin(Slot.class)
public abstract class R196W10CraftingSlotsMixin {
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void mite$lockedPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!player.isCreative() && MiteW10CraftingSlotState.isLocked((Slot) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void mite$lockedPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (MiteW10CraftingSlotState.isLocked((Slot) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "setChanged", at = @At("HEAD"))
    private void mite$slotChanged(CallbackInfo ci) {
        MiteW10CraftingSlotState.changed((Slot) (Object) this);
    }

    @Mixin(AbstractContainerMenu.class)
    public abstract static class Container {
        @Inject(method = "addSlot", at = @At("RETURN"))
        private void mite$bindCraftingSlot(Slot slot, CallbackInfoReturnable<Slot> cir) {
            MiteW10CraftingSlotState.bind((AbstractContainerMenu) (Object) this, cir.getReturnValue());
        }
    }
}
