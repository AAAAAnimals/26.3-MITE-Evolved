package com.mite.content;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;

/** RecipesMITE:165-171. Layer metadata is part of the ingredient identity. */
public final class MiteSnowRecipe extends CustomRecipe {
	private final int kind;
	public MiteSnowRecipe(int kind) {
		if (kind < 1 || kind > 7) throw new IllegalArgumentException("R196 snow kind " + kind);
		this.kind = kind;
	}
	public static final RecipeSerializer<MiteSnowRecipe> SERIALIZER = new RecipeSerializer<>(
			Codec.intRange(1, 7).fieldOf("kind").xmap(MiteSnowRecipe::new, r -> r.kind),
			StreamCodec.<RegistryFriendlyByteBuf, MiteSnowRecipe, Integer>composite(ByteBufCodecs.VAR_INT, r -> r.kind, MiteSnowRecipe::new));
	public static void register() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Identifier.fromNamespaceAndPath("mite", "r196_snow"), SERIALIZER);
	}
	private static int depth(ItemStack stack) {
		return stack.is(Items.SNOW) ? stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
				.apply(Blocks.SNOW.defaultBlockState()).getValue(SnowLayerBlock.LAYERS) : 0;
	}
	@Override public boolean matches(CraftingInput input, Level level) {
		int width = this.kind == 5 || this.kind == 6 ? 2 : 1;
		int height = this.kind >= 5 ? 2 : 1;
		if (input.width() != width || input.height() != height || input.ingredientCount() != width * height) return false;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (!(switch (this.kind) {
				case 1, 6 -> depth(stack) == 1;
				case 2, 5 -> stack.is(Items.SNOWBALL);
				case 3, 7 -> depth(stack) == 4;
				case 4 -> stack.is(Items.SNOW_BLOCK);
				default -> false;
			})) return false;
		}
		return true;
	}
	private static ItemStack snow(int depth, int count) {
		ItemStack result = new ItemStack(Items.SNOW, count);
		if (depth != 1) result.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(SnowLayerBlock.LAYERS, depth));
		return result;
	}
	@Override public ItemStack assemble(CraftingInput input) {
		return switch (this.kind) {
			case 1 -> new ItemStack(Items.SNOWBALL);
			case 2 -> snow(1, 1); case 3 -> snow(1, 4); case 4 -> snow(4, 2);
			case 5, 6 -> snow(4, 1); case 7 -> new ItemStack(Items.SNOW_BLOCK);
			default -> ItemStack.EMPTY;
		};
	}
	@Override public RecipeSerializer<MiteSnowRecipe> getSerializer() { return SERIALIZER; }
}
