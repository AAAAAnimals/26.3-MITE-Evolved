package com.mite.content;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * A512 recipe-local identity adapter. Canonical xl.c subtypes 0/3/4/15 are the
 * ordinary squid ink, cocoa, lapis and bone products (sc/anm/apr/zy), respectively.
 * Only the two firework-star recipe mixins call this adapter. It never mutates
 * item defaults, components, tags, acquisition, or another dye consumer.
 */
public final class R196FireworkDyeBridge {
    private R196FireworkDyeBridge() {
    }

    /** Null means the native ingredient/component path remains authoritative. */
    public static DyeColor materialColor(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(Items.INK_SAC)) {
            return DyeColor.BLACK;
        }
        if (stack.is(Items.COCOA_BEANS)) {
            return DyeColor.BROWN;
        }
        if (stack.is(Items.LAPIS_LAZULI)) {
            return DyeColor.BLUE;
        }
        if (stack.is(Items.BONE_MEAL)) {
            return DyeColor.WHITE;
        }
        return null;
    }

    public static boolean test(Ingredient ingredient, ItemStack stack) {
        return materialColor(stack) != null || ingredient.test(stack);
    }

    public static boolean has(ItemStack stack, DataComponentType<?> component) {
        return (component == DataComponents.DYE && materialColor(stack) != null) || stack.has(component);
    }

    @SuppressWarnings("unchecked")
    public static <T> T getOrDefault(ItemStack stack, DataComponentType<? extends T> component, T fallback) {
        DyeColor color = component == DataComponents.DYE ? materialColor(stack) : null;
        // The identity check above proves T is DyeColor for this replacement.
        return color != null ? (T) color : stack.getOrDefault(component, fallback);
    }
}
