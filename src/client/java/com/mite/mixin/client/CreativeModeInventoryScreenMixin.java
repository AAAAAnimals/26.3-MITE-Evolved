package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteContentRemoval;
import com.mite.content.MiteW10CraftingSlotState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clears only the W10 slot lock bypassed by creative catalog hotbar-key swaps. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
    @Shadow @Final private static SimpleContainer CONTAINER;
    @Shadow private static CreativeModeTab selectedTab;

    @WrapOperation(method = "extractTabButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/CreativeModeTab;getIconItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mite$drawFallbackForRemovedVanillaIcon(CreativeModeTab tab, Operation<ItemStack> original) {
        ItemStack icon = original.call(tab);
        if (!icon.isEmpty() && !MiteContentRemoval.isRemovedItem(icon)) return icon;

        var tabs = BuiltInRegistries.CREATIVE_MODE_TAB;
        if (tab == tabs.getValueOrThrow(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "mithril_axe"))
                    .map(ItemStack::new).orElse(icon);
        }
        if (tab == tabs.getValueOrThrow(CreativeModeTabs.COMBAT)) {
            return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "adamantium_sword"))
                    .map(ItemStack::new).orElse(icon);
        }
        return icon;
    }

    @Inject(method = "slotClicked", at = @At("RETURN"))
    private void mite$clearCreativeHotbarLock(@Nullable Slot slot, int slotId, int buttonNum,
            ContainerInput input, CallbackInfo ci) {
        if (slot == null || slot.container != CONTAINER
                || selectedTab.getType() == CreativeModeTab.Type.INVENTORY
                || input != ContainerInput.SWAP || buttonNum < 0 || buttonNum > 8
                || slot.getItem().isEmpty() || Minecraft.getInstance().player == null
                || !Minecraft.getInstance().player.isCreative()) return;

        Player player = Minecraft.getInstance().player;
        MiteW10CraftingSlotState.clearCreativeHotbarLock(player, buttonNum);
    }
}
