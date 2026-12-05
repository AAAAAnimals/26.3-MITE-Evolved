package com.mite.mixin;

import com.mite.content.MiteCraftingTier;
import com.mite.content.MiteDataSlotAdder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both the inventory and crafting table install their result slot through this method. */
@Mixin(AbstractCraftingMenu.class)
public abstract class R196CraftingTooltipSyncMixin {
    @Inject(method = "addResultSlot", at = @At("RETURN"))
    private void mite$syncResultWarnings(Player player, int x, int y, CallbackInfoReturnable<Slot> cir) {
        if (this instanceof MiteCraftingTier tier) {
            ((MiteDataSlotAdder) (Object) this).mite$addDataSlot(tier.mite$tooltipState());
        }
    }
}
