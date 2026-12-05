package com.mite.mixin;

import com.mite.content.MiteCraftingConditions;
import com.mite.content.MiteToolTable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 背包quickMoveStack不调用mayPickup，必须覆盖wd/awy同一制作门。 */
@Mixin(InventoryMenu.class)
public class InventoryCraftingGateMixin implements com.mite.content.MiteCraftingTier {
	@Unique private net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe> mite$recipe;
	@Override public int mite$getToolTableTier() { return -1; }
	@Override public void mite$setToolTableTier(int tier) { }
	@Override public net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe> mite$getMatchedRecipe() { return this.mite$recipe; }
	@Override public void mite$setMatchedRecipe(net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe> recipe) { this.mite$recipe = recipe; }

	@Unique private boolean mite$craftingProceed;
	@Unique private int mite$craftingTicks;
	@Unique private int mite$craftingPeriod = 25;
	@Unique private int mite$craftingExperienceCost;
	@Override public boolean mite$isCraftingProceed() { return this.mite$craftingProceed; }
	@Override public void mite$setCraftingProceed(boolean proceed) { this.mite$craftingProceed = proceed; }
	@Override public int mite$getCraftingPeriod() { return this.mite$craftingPeriod; }
	@Override public void mite$setCraftingPeriod(int period) { this.mite$craftingPeriod = period; }
	@Override public int mite$getCraftingTicks() { return this.mite$craftingTicks; }
	@Override public void mite$setCraftingTicks(int ticks) { this.mite$craftingTicks = ticks; }
	@Override public int mite$getCraftingExperienceCost() { return this.mite$craftingExperienceCost; }
	@Override public void mite$setCraftingExperienceCost(int cost) { this.mite$craftingExperienceCost = cost; }
	@Unique private int mite$craftingQualityIndex;
	@Override public int mite$getCraftingQualityIndex() { return this.mite$craftingQualityIndex; }
	@Override public void mite$setCraftingQualityIndex(int index) { this.mite$craftingQualityIndex = index; }
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void mite$gateBackpackCraft(Player player, int slot, CallbackInfoReturnable<ItemStack> cir) {
		if (slot == 0 && (MiteCraftingConditions.upperBodyInWeb(player)
				|| MiteToolTable.requiredTier(((InventoryMenu) (Object) this).getSlot(0).getItem(),
						com.mite.content.MiteVessels.recipeHasVesselComponent(this.mite$recipe)) >= 0)) {
			cir.setReturnValue(ItemStack.EMPTY);
		}
	}
}
