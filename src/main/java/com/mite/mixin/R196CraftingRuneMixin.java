package com.mite.mixin;


import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.server.level.ServerLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 制造台**选符文**（点击层）——{@code wd.crafting_result_index} 的符文石分支
 * （{@code wd:207-228 tryIncrementCraftingResultIndex}、{@code wd:240-254 getMaxCraftingResultIndex}、
 * {@code wd:262-297 setCraftingResultIndex/modifyStackForRightClicks}、{@code wd:315-333 getNumCraftingResults}）：
 * 合成结果为符文石时，右键结果槽在**子类型 0..15**（{@code getNumSubtypes() = 16}）间循环——`+1 < 16` 则 +1、否则回 0；
 * 索引变化时 {@code resetCraftingProgress()}（{@code bex:561-563} = {@code crafting_ticks = 0}），
 * 写入子类型后**无条件** {@code updatePlayerCrafting(player)}（符文石无品质 ⇒ 费用 0）。
 *
 * <p>与既有 {@code CraftingMenuMixin} 的品质选择器同为 {@code wd.crafting_result_index} 的两条分支（互斥：品质 vs 子类型）。
 *
 * <p><b>端口载体</b>：子类型 0 = {@code mite:runestone_<metal>}（canonical {@code magic_names[0]="Nul"}），
 * 子类型 1..15 = {@code mite:runestone_<metal>_<n>}。
 * <b>依赖（他窗）</b>：这 16×2 个**物品注册/图标/名称/贴图**属主线 12 的**物品层**（C 窗，见 2026-10-14 归属裁决）；
 * 本 mixin 只做点击层选型；若某子类型物品尚未注册，{@code mite$runestoneSubtype} 返回 null 且**不推进索引**
 * （避免循环卡死），属**已登记的跨窗依赖**而非静默近似。
 */
@Mixin(CraftingMenu.class)
public class R196CraftingRuneMixin {
	@Unique
	private int mite$craftingRuneIndex;

	/** 基础符文石物品 → 金属名（{@code mithril}/{@code adamantium}），否则 null（canonical {@code item instanceof ItemRunestone}）。 */
	@Unique
	private static String mite$runestoneMetal(ItemStack stack) {
		return com.mite.content.MiteCraftingRules.runestoneMetal(stack);
	}

	@Unique
	private static ItemStack mite$runestoneSubtype(String metal, int rune) {
		return com.mite.content.MiteCraftingRules.runestoneSubtype(metal, rune);
	}

	@Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
	private static void mite$applyCraftingRune(AbstractContainerMenu menu, ServerLevel level, Player player,
			CraftingContainer container, ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipeHint,
			CallbackInfo ci) {
		if (!(menu instanceof CraftingMenu)) {
			return;
		}

		R196CraftingRuneMixin accessor = (R196CraftingRuneMixin) (Object) menu;

		ItemStack result = resultSlots.getItem(0);
		String metal = mite$runestoneMetal(result);

		if (metal == null) {
			return;
		}

		ItemStack subtype = mite$runestoneSubtype(metal, accessor.mite$craftingRuneIndex() & (R196_RUNESTONE_SUBTYPES - 1));

		if (subtype != null) {
			resultSlots.setItem(0, subtype);
		}
	}

	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true, require = 0)
	private void mite$cycleCraftingRune(int slotIndex, int buttonNum,
			net.minecraft.world.inventory.ContainerInput containerInput, Player player, CallbackInfo ci) {
		if (slotIndex != 0 || buttonNum != 1) {
			return;
		}

		CraftingMenu self = (CraftingMenu) (Object) this;
		ItemStack result = self.getSlot(0).getItem();
		String metal = mite$runestoneMetal(result);

		if (metal == null) {
			return;
		}

		// canonical wd:207-228 tryIncrementCraftingResultIndex：`index + 1 < num_crafting_results` 则 +1，否则回 0；
		// 符文石 num_crafting_results = getNumSubtypes() = 16（wd:328）、max index = 15（wd:249）、min = 0（wd:234）。
		int index = com.mite.content.MiteCraftingRules.nextRunestoneIndex(this.mite$craftingRuneIndex);
		ItemStack subtype = mite$runestoneSubtype(metal, index);

		if (subtype != null) {
			this.mite$craftingRuneIndex = index;
			self.getSlot(0).set(subtype);
			// canonical wd:270-273：结果索引变化 ⇒ player.resetCraftingProgress()（bex:561-563 = crafting_ticks = 0）。
			if (self instanceof com.mite.content.MiteCraftingTier tier) {
				tier.mite$setCraftingTicks(0);
			}

			// canonical wd:296 modifyStackForRightClicks 末尾**无条件** updatePlayerCrafting(player)
			// —— 符文石无品质 ⇒ item_stack.getQuality() = average、经验费用 = 0。
			if (player instanceof com.mite.player.MitePlayerData data
					&& player.level() instanceof ServerLevel level && self instanceof com.mite.content.MiteCraftingTier tier) {
				com.mite.content.MiteCraftingRules.updatePlayerCrafting(tier, player, data, subtype,
						com.mite.content.MiteQuality.AVERAGE, mite$craftingRuneDifficulty(self));
			}

			self.broadcastChanges();
		}

		ci.cancel();
	}

	/** canonical {@code wd.getNumSubtypes()} = 16（符文石子类型数；{@code wd:328} 的 {@code num_crafting_results}）。 */
	@Unique
	private static final int R196_RUNESTONE_SUBTYPES = com.mite.content.MiteCraftingRules.RUNESTONE_SUBTYPES;

	/** 当前合成格（槽 1..9）的配方难度 = Σ 组分（R196 RecipeHelper；与品质选择器同口径）。 */
	@Unique
	private static float mite$craftingRuneDifficulty(CraftingMenu menu) {
		float difficulty = 0.0F;

		for (int slot = 1; slot <= 9; slot++) {
			float component = com.mite.content.MiteCraftingDifficulty.componentDifficulty(menu.getSlot(slot).getItem());

			if (component > 0.0F) {
				difficulty += component;
			}
		}

		return difficulty;
	}

	@Unique
	private int mite$craftingRuneIndex() {
		return this.mite$craftingRuneIndex;
	}
}
