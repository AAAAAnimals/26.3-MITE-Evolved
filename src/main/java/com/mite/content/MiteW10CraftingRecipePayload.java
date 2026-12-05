package com.mite.content;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import com.mite.content.MiteW10CraftingClientContext.RecipeIdentity;

/** Full recipes in a supplied approved order, with explicit canonical recipe identity metadata. */
public record MiteW10CraftingRecipePayload(List<RecipeHolder<?>> recipes,
        Map<Identifier, RecipeIdentity> identities) implements CustomPacketPayload {
    public static final Type<MiteW10CraftingRecipePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("mite", "w10_crafting_recipes"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteW10CraftingRecipePayload> CODEC =
            CustomPacketPayload.codec(MiteW10CraftingRecipePayload::write, MiteW10CraftingRecipePayload::new);

    public MiteW10CraftingRecipePayload {
        recipes = List.copyOf(recipes);
        identities = Map.copyOf(identities);
        for (RecipeHolder<?> recipe : recipes) {
            if (!(recipe.value() instanceof CraftingRecipe)) {
                throw new IllegalArgumentException("Non-crafting recipe in crafting order: " + recipe.id());
            }
        }
    }

    private MiteW10CraftingRecipePayload(RegistryFriendlyByteBuf buffer) { this(read(buffer)); }
    private MiteW10CraftingRecipePayload(Decoded decoded) { this(decoded.recipes, decoded.identities); }
    private record Decoded(List<RecipeHolder<?>> recipes, Map<Identifier, RecipeIdentity> identities) { }

    private static Decoded read(RegistryFriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<RecipeHolder<?>> recipes = new ArrayList<>(size);
        Map<Identifier, RecipeIdentity> identities = new HashMap<>();
        for (int i = 0; i < size; ++i) {
            RecipeHolder<?> recipe = RecipeHolder.STREAM_CODEC.decode(buffer);
            recipes.add(recipe);
            identities.put(recipe.id().identifier(), RecipeIdentity.values()[buffer.readVarInt()]);
        }
        return new Decoded(recipes, identities);
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(recipes.size());
        for (RecipeHolder<?> recipe : recipes) {
            RecipeHolder.STREAM_CODEC.encode(buffer, recipe);
            buffer.writeVarInt(identities.getOrDefault(recipe.id().identifier(), RecipeIdentity.UNKNOWN).ordinal());
        }
    }

    /**
     * aaf:132/aag:8-16 order and awy:215 identity must both come from the canonical provider.
     * Missing identity stays UNKNOWN; neither modern recipe class nor key name proves zw.
     */
    public static void send(ServerPlayer player, List<RecipeHolder<?>> approvedOrder,
            Map<Identifier, RecipeIdentity> canonicalIdentities) {
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new MiteW10CraftingRecipePayload(approvedOrder, canonicalIdentities));
    }

    @Override public Type<MiteW10CraftingRecipePayload> type() { return TYPE; }
}
