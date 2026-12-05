package com.mite.content;

import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/** 让合成菜单携带所用工具台的硬度等级（R149）与当前匹配的合成配方（用于配方组件条件）。 */
public interface MiteCraftingTier {
    java.util.Map<MiteCraftingTier, net.minecraft.world.item.ItemStack> W10_LAST_RESULTS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
	int mite$getToolTableTier();

	void mite$setToolTableTier(int tier);

	/**
	 * 当前合成格匹配到的配方（服务端在 {@code CraftingMenu.slotChangedCraftingGrid} 时记录）。
	 * 仅用于判定「配方是否含容器组件」；客户端/未知时为 null。
	 */
	RecipeHolder<CraftingRecipe> mite$getMatchedRecipe();

	void mite$setMatchedRecipe(RecipeHolder<CraftingRecipe> recipe);

	/** 持续制作：玩家是否按住结果槽（canonical {@code bex.crafting_proceed}）。 */
	boolean mite$isCraftingProceed();

	void mite$setCraftingProceed(boolean proceed);

	/** 当前制作周期（tick，canonical {@code bex.crafting_period}）。 */
	int mite$getCraftingPeriod();

	void mite$setCraftingPeriod(int period);

	/** 已累计的制作 tick（canonical {@code bex.crafting_ticks}）。 */
	int mite$getCraftingTicks();

	void mite$setCraftingTicks(int ticks);

    /** Called once from the active player's logic tick; menu broadcasts only synchronize state. */
    default void mite$tickCraftingLogic() { }

	/** 本次制作经验费用（canonical {@code bex.crafting_experience_cost}）。 */
	int mite$getCraftingExperienceCost();

	void mite$setCraftingExperienceCost(int cost);

	/** 合成结果品质索引（canonical {@code wd.crafting_result_index}；品质由玩家右键结果槽循环选择）。 */
	int mite$getCraftingQualityIndex();

	void mite$setCraftingQualityIndex(int index);

	/** canonical MITEContainerCrafting:22-29 的「上一个结果栈」（判定结果是否更换）。 */
	default net.minecraft.world.item.ItemStack mite$getLastResultStack() {
        return W10_LAST_RESULTS.getOrDefault(this, net.minecraft.world.item.ItemStack.EMPTY);
	}

	default void mite$setLastResultStack(net.minecraft.world.item.ItemStack stack) {
        W10_LAST_RESULTS.put(this, stack);
	}

    java.util.Map<MiteCraftingTier, W10State> W10_STATES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    final class W10State {
        net.minecraft.world.item.Item item;
        RecipeHolder<CraftingRecipe> slotRecipe;
        float slotDifficulty;
        boolean slotMetadataInitialized;
        int tentativeCost;
        int consumption = 1; // CraftingResult:8; aaf:428 overrides for leather repair.
        int repairFailure;
        boolean shownButPrevented;
        MiteCraftingResult currentResult;
        MiteCraftingResult slotResult;
        boolean supplementTransaction;
        final net.minecraft.world.inventory.DataSlot tooltipState = net.minecraft.world.inventory.DataSlot.standalone();
    }

    default W10State mite$craftingState() {
        return W10_STATES.computeIfAbsent(this, ignored -> new W10State());
    }

    default net.minecraft.world.inventory.DataSlot mite$tooltipState() { return mite$craftingState().tooltipState; }

    /** CURRENT follows every match; SLOT changes only when the raw stacks differ. */
    default MiteCraftingResult mite$getCurrentCraftingResult() { return mite$craftingState().currentResult; }
    default MiteCraftingResult mite$getSlotCraftingResult() { return mite$craftingState().slotResult; }

    /** wd:305 consumes the result's stored difficulty, including explicit recipe overrides. */
    default float mite$getCraftingSlotDifficulty() {
        MiteCraftingResult result = mite$getSlotCraftingResult();
        return result == null ? mite$craftingState().slotDifficulty : result.difficulty();
    }

    default int mite$getCraftingConsumption() {
        MiteCraftingResult result = mite$getSlotCraftingResult();
        return result == null ? mite$craftingState().consumption : result.consumption();
    }
    default void mite$setCraftingConsumption(int consumption) { mite$craftingState().consumption = consumption; }
    default boolean mite$isSupplementTransaction() { return mite$craftingState().supplementTransaction; }
    default void mite$setSupplementTransaction(boolean active) { mite$craftingState().supplementTransaction = active; }

    default net.minecraft.world.item.Item mite$getCraftingItem() { return mite$craftingState().item; }
    default void mite$setCraftingItem(net.minecraft.world.item.Item item) { mite$craftingState().item = item; }
    default int mite$getCraftingExperienceCostTentative() { return mite$craftingState().tentativeCost; }
    default void mite$setCraftingExperienceCostTentative(int cost) { mite$craftingState().tentativeCost = cost; }
    default int mite$getRepairFailureCondition() { return mite$craftingState().repairFailure; }
    default void mite$setRepairFailureCondition(int fail) { mite$craftingState().repairFailure = fail; }
    default boolean mite$isResultShownButPrevented() { return mite$craftingState().shownButPrevented; }
    default void mite$setResultShownButPrevented(boolean prevented) { mite$craftingState().shownButPrevented = prevented; }

    /** bex:552-558 clears five fields; tentative cost belongs to the caller's prior step. */
    default void mite$clearCrafting() {
        mite$setCraftingItem(null);
        mite$setCraftingPeriod(0);
        mite$setCraftingProceed(false);
        mite$setCraftingTicks(0);
        mite$setCraftingExperienceCost(0);
    }
}
