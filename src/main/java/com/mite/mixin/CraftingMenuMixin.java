package com.mite.mixin;

import com.mite.content.MiteCraftingTier;
import com.mite.content.MiteToolTable;
import com.mite.content.MiteVessels;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R149：3x3 合成菜单记录所用工具台硬度，并拦截 shift-click 合成；
 * 同时让 {@code stillValid} 接受 MITE 工具台（否则下一 tick 会关闭工具台）。
 *
 * <p>出处：{@code awy.java:185-192}（防止从结果槽取出）、{@code bex.java:512}。
 */
@Mixin(CraftingMenu.class)
public class CraftingMenuMixin implements MiteCraftingTier {
	@Shadow
	@Final
	private ContainerLevelAccess access;

	@Unique
	private int mite$toolTableTier = -1;

	@Unique
	private RecipeHolder<CraftingRecipe> mite$matchedRecipe;

	@Override
	public int mite$getToolTableTier() {
		return this.mite$toolTableTier;
	}

	@Override
	public void mite$setToolTableTier(int tier) {
		this.mite$toolTableTier = tier;
	}

	@Override
	public RecipeHolder<CraftingRecipe> mite$getMatchedRecipe() {
		return this.mite$matchedRecipe;
	}

	@Override
	public void mite$setMatchedRecipe(RecipeHolder<CraftingRecipe> recipe) {
		this.mite$matchedRecipe = recipe;
	}

	@Unique
	private boolean mite$craftingProceed;

	@Unique
	private int mite$craftingTicks;

	@Unique
	private int mite$craftingPeriod = 25;

	@Unique
	private int mite$craftingExperienceCost;

	@Unique
	private int mite$craftingQualityIndex;

	/** canonical MITEContainerCrafting:22-29 的「上一个结果栈」。 */
	@Unique
	private ItemStack mite$lastResultStack = ItemStack.EMPTY;

	@Override
	public boolean mite$isCraftingProceed() {
		return this.mite$craftingProceed;
	}

	@Override
	public void mite$setCraftingProceed(boolean proceed) {
		this.mite$craftingProceed = proceed;
	}

	@Override
	public int mite$getCraftingPeriod() {
		return this.mite$craftingPeriod;
	}

	@Override
	public void mite$setCraftingPeriod(int period) {
		this.mite$craftingPeriod = period;
	}

	@Override
	public int mite$getCraftingTicks() {
		return this.mite$craftingTicks;
	}

	@Override
	public void mite$setCraftingTicks(int ticks) {
		this.mite$craftingTicks = ticks;
	}

	@Override
	public int mite$getCraftingExperienceCost() {
		return this.mite$craftingExperienceCost;
	}

	@Override
	public void mite$setCraftingExperienceCost(int cost) {
		this.mite$craftingExperienceCost = cost;
	}

	@Override
	public int mite$getCraftingQualityIndex() {
		return this.mite$craftingQualityIndex;
	}

	@Override
	public void mite$setCraftingQualityIndex(int index) {
		this.mite$craftingQualityIndex = index;
	}

	@Override
	public ItemStack mite$getLastResultStack() {
		return this.mite$lastResultStack;
	}

	@Override
	public void mite$setLastResultStack(ItemStack stack) {
		this.mite$lastResultStack = stack;
	}

	/**
	 * 服务端在合成格变化/配方放置时记录匹配配方，供桶组件条件判定（canonical {@code RecipeHelper.java:84}）。
	 * 在 {@code CraftingMenu.slotChangedCraftingGrid} HEAD 用与其他逻辑相同的查找（含 recipeHint）再现匹配配方。
	 */
	@Inject(method = "slotChangedCraftingGrid", at = @At("HEAD"))
	private static void mite$captureMatchedRecipe(AbstractContainerMenu menu, ServerLevel level, Player player,
			CraftingContainer container, ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipeHint, CallbackInfo ci) {
		if (menu instanceof MiteCraftingTier tier) {
			RecipeHolder<CraftingRecipe> recipe = level.getServer().getRecipeManager()
					.getRecipeFor(RecipeType.CRAFTING, container.asCraftInput(), level, recipeHint)
					.orElse(null);
			tier.mite$setMatchedRecipe(recipe);


		}
	}

	/** 26.3 只认 Blocks.CRAFTING_TABLE；这里额外接受 MITE 工具台。 */
	@Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
	private void mite$allowToolTables(Player player, CallbackInfoReturnable<Boolean> cir) {
		boolean valid = this.access.evaluate((level, pos) -> {
			if (!level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)
					&& MiteToolTable.tierOf(level.getBlockState(pos).getBlock()) < 0) {
				return false;
			}

			return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
		}, false);

		cir.setReturnValue(valid);
	}

	/**
	 * R196 合成结果品质：{@code wd:262-345 setCraftingResultIndex} 把结果品质设为所选索引；
	 * 品质可选范围 {@code [min, max]} 见 {@link com.mite.content.MiteCraftingQuality#qualityRange}。
	 * 在 {@code slotChangedCraftingGrid} 末尾按当前索引写入结果品质（含首次生成时钳制到范围内）。
	 */
	@Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
	private static void mite$applyCraftingQuality(AbstractContainerMenu menu, ServerLevel level, Player player,
			CraftingContainer container, ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipeHint,
			CallbackInfo ci) {
		if (menu instanceof net.minecraft.world.inventory.AbstractCraftingMenu crafting) {
			com.mite.content.MiteCraftingGate.refreshResult(crafting, player);
		}
	}

	/**
	 * R196 {@code wd:196-228}：右键结果槽（button 1）循环品质索引（{@code tryIncrementCraftingResultIndex}）：
	 * 未达上限则 +1，否则回到下限；品质物品走品质范围，其它物品沿用原版多结果循环（端口未建模，忽略）。
	 */
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true, require = 0) // 26.3: clicked 声明于 AbstractContainerMenu（见 MiteContainerMenuClickMixin）
	private void mite$cycleCraftingQuality(int slotIndex, int buttonNum,
			net.minecraft.world.inventory.ContainerInput containerInput, Player player, CallbackInfo ci) {
		if (slotIndex != 0 || buttonNum != 1 || !(player instanceof com.mite.player.MitePlayerData data)
				|| !(player.level() instanceof ServerLevel level)) {
			return;
		}

		CraftingMenu self = (CraftingMenu) (Object) this;

		if (!(self instanceof MiteCraftingTier tier)) {
			return;
		}

		ItemStack result = self.getSlot(0).getItem();

		if (result.isEmpty() || !com.mite.content.MiteItemQuality.hasQuality(result)
				|| com.mite.content.MiteCraftingGate.isCombineRepair(tier)) {
			return;
		}

		float difficulty = this.mite$recipeDifficulty();
		int[] range = com.mite.content.MiteCraftingQuality.qualityRange(player, data, level, result, difficulty);
		int index = tier.mite$getCraftingQualityIndex();

		if (range[1] <= range[0]) {
			ci.cancel();
			return;
		}

		index = index + 1 <= range[1] ? index + 1 : range[0];
		tier.mite$setCraftingQualityIndex(index);
		tier.mite$setCraftingTicks(0);
		com.mite.content.MiteQuality.set(result, com.mite.content.MiteQuality.get(index));
		// canonical wd:299-311：写入品质后**立即**按新品质重算周期与经验费用
		com.mite.content.MiteCraftingRules.updatePlayerCrafting(tier, player, data, result,
				com.mite.content.MiteQuality.get(index), difficulty);
		self.broadcastChanges();
		ci.cancel();
	}

	/** wd:299-311 uses the slot's CraftingResult difficulty, including explicit recipe overrides. */
	@Unique
	private float mite$recipeDifficulty() {
		return ((MiteCraftingTier) (Object) this).mite$getCraftingSlotDifficulty();
	}

	/** R196 vl.b:57-67: inventory shift-click only moves between inventory and hotbar. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "quickMoveStack",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/CraftingMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z"))
	private boolean mite$noShiftInsertIntoCrafting(CraftingMenu menu, ItemStack stack, int start, int end,
			boolean reverse, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
		return start == 1 && end == 10 ? false : original.call(menu, stack, start, end, reverse);
	}

	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void mite$gateShiftCraft(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
		if (slotIndex != 0) {
			return;
		}
		if (com.mite.content.MiteCraftingConditions.upperBodyInWeb(player)) {
			cir.setReturnValue(ItemStack.EMPTY);
			return;
		}

		CraftingMenu self = (CraftingMenu) (Object) this;
		boolean hasVesselComponent = MiteVessels.recipeHasVesselComponent(this.mite$matchedRecipe);
		int required = MiteToolTable.requiredTier(self.getSlot(0).getItem(), hasVesselComponent);

		if (required >= 0 && this.mite$toolTableTier < required) {
			cir.setReturnValue(ItemStack.EMPTY);
		}
	}
}
