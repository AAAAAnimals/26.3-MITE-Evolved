package com.mite.content;

import com.mite.mixin.AbstractCraftingMenuAccessor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;

/** R196 wd:147-186,207-353 / MITEContainerCrafting:22-29. */
public final class MiteCraftingGate {
    private MiteCraftingGate() { }

    public static final int HINT_READY = 1;
    public static final int HINT_TOOL_BENCH = 2;
    public static final int HINT_TOOL_MISSING = 4;
    public static final int HINT_TOOL_WEAK = 8;
    public static final int HINT_DAMAGED_COMPONENT = 16;
    public static final int HINT_REPAIR_SKILL = 32;
    public static final int HINT_REPAIR_ANVIL = 64;

    /** awy:173-228. Synchronize display facts; the actual crafting checks still run on the server. */
    private static void updateTooltipState(AbstractCraftingMenu menu, MiteCraftingTier tier,
            MiteCraftingResult current) {
        ItemStack output = current.raw();
        int hints = HINT_READY;
        if (!output.isEmpty()) {
            var requirement = MiteW10CraftingClientContext.toolRequirement(tier, output);
            Float durability = requirement.durability();
            if (!requirement.known()) {
                int existingTier = MiteToolTable.requiredTier(output, MiteVessels.recipeHasVesselComponent(current.recipe()));
                if (existingTier >= 0) durability = (float) existingTier;
            }
            if (durability != null) {
                int actual = tier.mite$getToolTableTier();
                if (!(menu instanceof net.minecraft.world.inventory.CraftingMenu)) hints |= HINT_TOOL_BENCH;
                else if (actual < 0) hints |= HINT_TOOL_MISSING;
                else if (durability > actual) hints |= HINT_TOOL_WEAK;
            }
            if (!current.isRepair() && hasDamagedItem(((AbstractCraftingMenuAccessor) menu).mite$craftSlots())) {
                hints |= HINT_DAMAGED_COMPONENT;
            }
            if (tier.mite$getRepairFailureCondition() == 1) hints |= HINT_REPAIR_SKILL;
            else if (tier.mite$getRepairFailureCondition() == 2) hints |= HINT_REPAIR_ANVIL;
        }
        tier.mite$tooltipState().set(hints);
    }

    public static boolean hasDamagedItem(CraftingContainer matrix) {
        for (ItemStack stack : matrix.getItems()) {
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.getDamageValue() > 0) return true;
        }
        return false;
    }

    /** Legacy tooltip signature; only the two actual aaf repair branches qualify. */
    public static boolean isRepairResult(ItemStack output, CraftingContainer matrix) {
        return MiteCraftingResult.hasRepairInputs(output, matrix);
    }

    public static boolean isCombineRepair(MiteCraftingTier tier) {
        MiteCraftingResult result = tier.mite$getSlotCraftingResult();
        if (result != null) return result.kind() == MiteCraftingResult.Kind.COMBINE_REPAIR;
        return tier.mite$getMatchedRecipe() != null
                && tier.mite$getMatchedRecipe().value() instanceof net.minecraft.world.item.crafting.RepairItemRecipe;
    }

    /** MITEContainerCrafting:22-29: recalculate CURRENT, replace SLOT only on raw inequivalence. */
    public static void refreshResult(AbstractCraftingMenu menu, Player player) {
        if (!(menu instanceof MiteCraftingTier tier) || !(player instanceof com.mite.player.MitePlayerData)) return;
        tier.mite$setRepairFailureCondition(0); // aaf:297-300, before matching/repair checks.
        MiteCraftingResult current = MiteCraftingResult.find(menu, player);
        var state = tier.mite$craftingState();
        state.currentResult = current;
        tier.mite$setMatchedRecipe(current.recipe());
        if (!player.level().isClientSide()) updateTooltipState(menu, tier, current);
        ItemStack raw = current.raw();
        if (!ItemStack.matches(raw, tier.mite$getLastResultStack())) {
            tier.mite$clearCrafting();
            tier.mite$setLastResultStack(raw.copy());
            state.slotResult = current;
            state.slotRecipe = current.recipe();
            state.slotDifficulty = current.difficulty();
            state.consumption = current.consumption();
            state.slotMetadataInitialized = true;
            menu.getSlot(0).set(raw.copy());
            int initialIndex = 0;
            if (!raw.isEmpty() && MiteItemQuality.hasQuality(raw)) {
                initialIndex = current.qualityOverride() == null
                        ? minimumQuality(player, current, raw).ordinal() : current.qualityOverride().ordinal();
            }
            setCraftingResultIndex(menu, player, initialIndex);
        } else if (state.slotResult != null && !raw.isEmpty() && MiteItemQuality.hasQuality(raw)) {
            // Native slotChangedCraftingGrid unconditionally overwrites the display before this refresh.
            // Recreate the retained SLOT display, without calling index/range/progress/XP updates.
            ItemStack restored = tier.mite$getLastResultStack().copy();
            MiteQuality quality = state.slotResult.qualityOverride() == null
                    ? MiteQuality.get(tier.mite$getCraftingQualityIndex()) : state.slotResult.qualityOverride();
            MiteQuality.set(restored, quality);
            if (!ItemStack.matches(menu.getSlot(0).getItem(), restored)) menu.getSlot(0).set(restored);
        }
    }

    /** wd:230-259: caller clears all five fields AFTER index modification if it changed. */
    public static boolean checkCraftingResultIndex(AbstractCraftingMenu menu, Player player) {
        MiteCraftingTier tier = (MiteCraftingTier) menu;
        int previous = tier.mite$getCraftingQualityIndex();
        setCraftingResultIndex(menu, player, previous);
        return previous != tier.mite$getCraftingQualityIndex();
    }

    private static void setCraftingResultIndex(AbstractCraftingMenu menu, Player player, int index) {
        MiteCraftingTier tier = (MiteCraftingTier) menu;
        MiteCraftingResult slot = tier.mite$getSlotCraftingResult();
        ItemStack output = menu.getSlot(0).getItem();
        if (slot == null || output.isEmpty()) {
            tier.mite$clearCrafting();
            return;
        }
        // wd:264-267: an override must short-circuit min/max computations and their curse queries.
        if (slot.qualityOverride() != null) index = slot.qualityOverride().ordinal();
        else {
            int[] range = qualityRange(player, tier, output);
            index = net.minecraft.util.Mth.clamp(index, range[0], range[1]);
        }
        if (index != tier.mite$getCraftingQualityIndex()) {
            tier.mite$setCraftingQualityIndex(index);
            tier.mite$setCraftingTicks(0);
        }
        if (MiteItemQuality.hasQuality(output)) MiteQuality.set(output, MiteQuality.get(index));
        else {
            String metal = MiteCraftingRules.runestoneMetal(output);
            if (metal != null) {
                ItemStack subtype = MiteCraftingRules.runestoneSubtype(metal, index);
                if (subtype != null) {
                    subtype.setCount(output.getCount());
                    menu.getSlot(0).set(subtype);
                    output = subtype;
                }
            }
        }
        if (player instanceof com.mite.player.MitePlayerData data) {
            MiteCraftingRules.updatePlayerCrafting(tier, player, data, output, MiteQuality.of(output), slot.difficulty());
        }
    }

    private static MiteQuality minimumQuality(Player player, MiteCraftingResult result, ItemStack output) {
        if (!(player instanceof com.mite.player.MitePlayerData data)) return MiteQuality.AVERAGE;
        return MiteCraftingQuality.getMinCraftingQuality(data,
                MiteW10CraftingClientContext.skillsEnabled(player), MiteLevel.experienceLevel(player), result.skillsets());
    }

    public static int[] qualityRange(Player player, MiteCraftingTier tier, ItemStack output) {
        MiteCraftingResult slot = tier.mite$getSlotCraftingResult();
        if (slot != null && slot.qualityOverride() != null) {
            int fixed = slot.qualityOverride().ordinal();
            return new int[]{fixed, fixed};
        }
        if (MiteItemQuality.hasQuality(output) && player instanceof com.mite.player.MitePlayerData data) {
            int[] skillsets = resultSkillsets(tier, output);
            boolean skills = MiteW10CraftingClientContext.skillsEnabled(player);
            int level = MiteLevel.experienceLevel(player);
            MiteQuality minimum = MiteCraftingQuality.getMinCraftingQuality(data, skills, level, skillsets);
            MiteQuality maximum = MiteCraftingQuality.getMaxCraftingQuality(data, skills, player.totalExperience,
                    level, tier.mite$getCraftingSlotDifficulty(), MiteItemQuality.maxQuality(output), skillsets);
            return new int[]{minimum.ordinal(), maximum.ordinal()};
        }
        return new int[]{0, MiteCraftingRules.runestoneMetal(output) == null
                ? 0 : MiteCraftingRules.RUNESTONE_SUBTYPES - 1};
    }

    /** MITEContainerCrafting:62-78. No maturation/consumption in this refresh slice. */
    public static void updateState(AbstractCraftingMenu menu, Player player) {
        if (!(menu instanceof MiteCraftingTier tier)) return;
        refreshResult(menu, player);
        if (checkCraftingResultIndex(menu, player)) tier.mite$clearCrafting();
        if (player.level().isClientSide()) tier.mite$setCraftingExperienceCostTentative(0);
        if (!canPlayerCraft(menu, player)) {
            if (player.level().isClientSide() && tier.mite$isResultShownButPrevented()) {
                tier.mite$setCraftingExperienceCostTentative(tier.mite$getCraftingExperienceCost());
            }
            tier.mite$clearCrafting();
        }
    }

    public static boolean canPlayerCraft(AbstractCraftingMenu menu, Player player) {
        ItemStack output = menu.getSlot(0).getItem();
        if (output.isEmpty()) return false;
        int requiredTier = menu instanceof MiteCraftingTier tier
                ? MiteToolTable.requiredTier(output, MiteVessels.recipeHasVesselComponent(tier.mite$getMatchedRecipe()))
                : MiteToolTable.requiredTier(output);
        if (requiredTier >= 0 && MiteToolTable.currentTier(player) < requiredTier) return false;
        if (MiteCraftingConditions.upperBodyInWeb(player)) return false;
        if (skillsGateFails(menu, player, output)) return false;
        if (output.getItem() instanceof MiteCoinItem coin
                && player.totalExperience < coin.experienceValue() * output.getCount()) return false;
        if (menu instanceof MiteCraftingTier tier
                && (tier.mite$getRepairFailureCondition() != 0 || tier.mite$isResultShownButPrevented())) return false;
        CraftingContainer matrix = ((AbstractCraftingMenuAccessor) menu).mite$craftSlots();
        MiteCraftingResult current = menu instanceof MiteCraftingTier tier ? tier.mite$getCurrentCraftingResult() : null;
        // wd:177-178 uses CURRENT.isRepair, never "same output item as a damaged input".
        return !hasDamagedItem(matrix) || (current != null && current.isRepair());
    }

    public static boolean hasSkillsForCraftingResult(Player player, MiteCraftingTier tier, ItemStack output) {
        if (!(player instanceof com.mite.player.MitePlayerData data)) return true;
        return MiteCraftingQuality.hasAnyOfTheseSkillsets(data, resultSkillsets(tier, output));
    }

    public static int[] resultSkillsets(MiteCraftingTier tier, ItemStack output) {
        MiteCraftingResult slot = tier.mite$getSlotCraftingResult();
        return slot == null ? MiteSkillsets.defaultSkillsetFor(output) : slot.skillsets();
    }

    /** wd:157-159: quality bypass applies to every recipe EXCEPT zw (leather dye), not leather repair. */
    private static boolean skillsGateFails(AbstractCraftingMenu menu, Player player, ItemStack output) {
        if (!(player instanceof com.mite.player.MitePlayerData data)
                || !MiteW10CraftingClientContext.skillsEnabled(player)) return false;
        MiteCraftingTier tier = menu instanceof MiteCraftingTier value ? value : null;
        MiteCraftingResult slot = tier == null ? null : tier.mite$getSlotCraftingResult();
        boolean dye = slot != null && slot.kind() == MiteCraftingResult.Kind.LEATHER_DYE;
        if (MiteItemQuality.hasQuality(output) && !dye) return false;
        return !MiteCraftingQuality.hasAnyOfTheseSkillsets(data,
                tier == null ? MiteSkillsets.defaultSkillsetFor(output) : resultSkillsets(tier, output));
    }
}
