package com.mite.mixin;

import com.mite.content.R196FireworkDyeBridge;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.FireworkStarFadeRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A512: canonical zz.java:115-143, preserving the native target-copy/update path. */
@Mixin(FireworkStarFadeRecipe.class)
public abstract class R196FireworkDyeFadeBridgeMixin {
    @Redirect(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Ingredient;test(Lnet/minecraft/world/item/ItemStack;)Z",
            ordinal = 0), require = 1, allow = 1)
    private boolean mite$fireworkDyeFadeMatches(Ingredient ingredient, ItemStack stack) {
        return R196FireworkDyeBridge.test(ingredient, stack);
    }

    @Redirect(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;has(Lnet/minecraft/core/component/DataComponentType;)Z"),
            require = 1, allow = 1)
    private boolean mite$fireworkDyeFadeHas(ItemStack stack, DataComponentType<?> component) {
        return R196FireworkDyeBridge.has(stack, component);
    }

    @Redirect(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Ingredient;test(Lnet/minecraft/world/item/ItemStack;)Z",
            ordinal = 0), require = 1, allow = 1)
    private boolean mite$fireworkDyeFadeAssemble(Ingredient ingredient, ItemStack stack) {
        return R196FireworkDyeBridge.test(ingredient, stack);
    }

    @Redirect(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1, allow = 1)
    private <T> T mite$fireworkDyeFadeColor(ItemStack stack, DataComponentType<? extends T> component, T fallback) {
        return R196FireworkDyeBridge.getOrDefault(stack, component, fallback);
    }
}
