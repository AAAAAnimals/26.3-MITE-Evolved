package com.mite.content;

import java.util.List;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** RecipesMITE:179-180 / aaf:510-516 / aaj:90-103. Only the eighteen rod conversions opt in. */
public final class MiteTagPropagatingShapelessRecipe extends ShapelessRecipe {
    // Keep the host shapeless codec, matching, placement and display contract. The four
    // fields mirror its private fields solely so this serializer can encode its subclass.
    public static final MapCodec<ShapelessRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(
                    Recipe.CommonInfo.MAP_CODEC.forGetter(o -> ((MiteTagPropagatingShapelessRecipe) o).miteCommonInfo),
                    CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> ((MiteTagPropagatingShapelessRecipe) o).miteBookInfo),
                    ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> ((MiteTagPropagatingShapelessRecipe) o).miteResult),
                    Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(o -> ((MiteTagPropagatingShapelessRecipe) o).miteIngredients)
            ).apply(i, MiteTagPropagatingShapelessRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, o -> ((MiteTagPropagatingShapelessRecipe) o).miteCommonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, o -> ((MiteTagPropagatingShapelessRecipe) o).miteBookInfo,
            ItemStackTemplate.STREAM_CODEC, o -> ((MiteTagPropagatingShapelessRecipe) o).miteResult,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), o -> ((MiteTagPropagatingShapelessRecipe) o).miteIngredients,
            MiteTagPropagatingShapelessRecipe::new);
    public static final RecipeSerializer<ShapelessRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final Recipe.CommonInfo miteCommonInfo;
    private final CraftingRecipe.CraftingBookInfo miteBookInfo;
    private final ItemStackTemplate miteResult;
    private final List<Ingredient> miteIngredients;

    private MiteTagPropagatingShapelessRecipe(Recipe.CommonInfo commonInfo,
            CraftingRecipe.CraftingBookInfo bookInfo, ItemStackTemplate result, List<Ingredient> ingredients) {
        super(commonInfo, bookInfo, result, ingredients);
        this.miteCommonInfo = commonInfo;
        this.miteBookInfo = bookInfo;
        this.miteResult = result;
        this.miteIngredients = ingredients;
    }

    public static void register() {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                Identifier.fromNamespaceAndPath("mite", "tag_propagating_shapeless"), SERIALIZER);
    }

    @Override
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack output = super.assemble(input);
        DataComponentPatch lastTag = DataComponentPatch.EMPTY;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack component = input.getItem(slot);
            if (!component.isEmpty()) {
                // ye:104-120 stores damage outside tag; aaj copies tag alone. An
                // explicit zero/nonzero damage patch must neither select nor overwrite it.
                DataComponentPatch tag = component.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE);
                if (!tag.isEmpty()) lastTag = tag;
            }
        }
        // aaj:94-98 replaces the entire tag with the LAST tagged input, rather than
        // merging tags from all inputs. Component values are immutable host values.
        if (!lastTag.isEmpty()) output.applyComponents(lastTag);
        return output;
    }
}
