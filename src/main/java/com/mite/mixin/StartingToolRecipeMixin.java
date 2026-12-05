package com.mite.mixin;

import com.mite.content.MiteStartingToolRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aai特殊匹配挂真实RecipeManager，背包/工具台共用，产物及扣料仍走标准配方槽。 */
@Mixin(ShapedRecipe.class)
public class StartingToolRecipeMixin {
	@Inject(method = "matches", at = @At("HEAD"), cancellable = true)
	private void mite$startingTools(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> cir) {
		var result = ((ShapedRecipe)(Object)this).assemble(input);
		var id = BuiltInRegistries.ITEM.getKey(result.getItem());
		if (!id.getNamespace().equals("mite") || !java.util.Set.of("flint_knife", "flint_hatchet", "flint_shovel", "flint_axe",
				"obsidian_knife", "obsidian_hatchet", "obsidian_shovel", "obsidian_axe").contains(id.getPath())) return;
		int width = Math.max(2, input.width()), height = Math.max(2, input.height());
		var slots = new MiteStartingToolRecipe.Ingredient[width * height];
		java.util.Arrays.fill(slots, MiteStartingToolRecipe.Ingredient.EMPTY);
		for (int y=0;y<input.height();y++) for(int x=0;x<input.width();x++) {
			var item=input.getItem(x+y*input.width());
			slots[x+y*width]=item.isEmpty()?MiteStartingToolRecipe.Ingredient.EMPTY
					:item.is(Items.FLINT)?MiteStartingToolRecipe.Ingredient.FLINT
					:item.is(Items.OBSIDIAN)?MiteStartingToolRecipe.Ingredient.OBSIDIAN
					:item.is(Items.STICK)?MiteStartingToolRecipe.Ingredient.STICK
					:item.is(Items.STRING)?MiteStartingToolRecipe.Ingredient.STRING
					:BuiltInRegistries.ITEM.getKey(item.getItem()).toString().equals("mite:sinew")?MiteStartingToolRecipe.Ingredient.SINEW
					:MiteStartingToolRecipe.Ingredient.OTHER;
		}
		// aai:51-58：4 flint + 4 obsidian 工具同规则；此前 `substring("flint_".length())` 使
		// "obsidian_knife" → "an_knife"（亦须按 obsidian 头部材质匹配，否则恒 false）。
		String path = id.getPath();
		MiteStartingToolRecipe.Ingredient head = path.startsWith("obsidian_")
				? MiteStartingToolRecipe.Ingredient.OBSIDIAN : MiteStartingToolRecipe.Ingredient.FLINT;
		cir.setReturnValue(MiteStartingToolRecipe.matches(slots,width,height,
				path.replaceFirst("^(flint|obsidian)_", ""), head));
	}
}
