package com.mite.client;

import java.util.List;
import com.mite.content.MiteW10CraftingClientContext;
import com.mite.content.MiteW10CraftingRecipePayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/** A real ordered recipe mirror. No result-stack inference or recipe-book-display reconstruction. */
public final class MiteW10CraftingClientRecipes {
    private static List<RecipeHolder<?>> recipes = List.of();
    private static java.util.Map<net.minecraft.resources.Identifier,
            MiteW10CraftingClientContext.RecipeIdentity> identities = java.util.Map.of();
    private static boolean received;
    private MiteW10CraftingClientRecipes() { }

    public static void install() {
        MiteW10CraftingClientContext.install(MiteW10CraftingClientRecipes::findRecipe,
                MiteSkillSettingsClient::skillsEnabled, MiteW10CraftingClientRecipes::identityOf);
    }

    public static void receive(MiteW10CraftingRecipePayload payload) {
        recipes = payload.recipes();
        identities = payload.identities();
        received = true;
    }

    public static boolean isReceived() { return received; }

    public static MiteW10CraftingClientContext.RecipeIdentity identityOf(
            net.minecraft.resources.Identifier recipeId) {
        return identities.getOrDefault(recipeId, MiteW10CraftingClientContext.RecipeIdentity.UNKNOWN);
    }

    public static void clear() {
        recipes = List.of();
        identities = java.util.Map.of();
        received = false;
    }

    private static RecipeHolder<CraftingRecipe> findRecipe(AbstractCraftingMenu menu, Player player) {
        var input = ((com.mite.mixin.AbstractCraftingMenuAccessor) menu).mite$craftSlots().asCraftInput();
        if (input.isEmpty()) return null;
        for (RecipeHolder<?> recipe : recipes) {
            // Payload construction already enforces the actual CraftingRecipe type.
            CraftingRecipe crafting = (CraftingRecipe) recipe.value();
            if (crafting.matches(input, player.level())
                    && !MiteW10CraftingClientContext.isRecipeForbidden(menu, crafting)) {
                return new RecipeHolder<>(recipe.id(), crafting);
            }
        }
        return null;
    }
}
