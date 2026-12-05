package com.mite.mixin.client;

import java.util.ArrayList;
import java.util.List;
import com.mite.client.MiteW10CraftingClientRecipes;
import com.mite.content.MiteCoinItem;
import com.mite.content.MiteCraftingConditions;
import com.mite.content.MiteCraftingGate;
import com.mite.content.MiteCraftingTier;
import com.mite.content.MiteItemQuality;
import com.mite.content.MiteSkill;
import com.mite.content.MiteW10CraftingClientContext;
import com.mite.mixin.AbstractCraftingMenuAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** awy:159-241, only the actual hovered crafting result; anvil and other result menus are excluded. */
@Mixin(AbstractContainerScreen.class)
public abstract class R196W10CraftingResultTooltipMixin {
    @Shadow protected AbstractContainerMenu menu;
    @Shadow protected Slot hoveredSlot;

    @Inject(method = "getTooltipFromContainerItem", at = @At("RETURN"), cancellable = true)
    private void mite$resultTooltip(ItemStack item, CallbackInfoReturnable<List<Component>> cir) {
        var player = Minecraft.getInstance().player;
        if (player == null || !(menu instanceof AbstractCraftingMenu crafting)
                || !(menu instanceof MiteCraftingTier tier) || !(hoveredSlot instanceof ResultSlot)
                || hoveredSlot.getItem() != item) return;
        tier.mite$setResultShownButPrevented(false);
        // ye:800-826 belongs to the result stack tooltip, independently of awy's recipe/tool warnings.
        // The active maturation adapter is server-side; its fee/index are synchronized even when
        // the optional client recipe provider has not completed its cutover.
        List<Component> lines = new ArrayList<>(cir.getReturnValue());
        int cost = tier.mite$getCraftingExperienceCost();
        if (cost == 0) cost = tier.mite$getCraftingExperienceCostTentative();
        if (cost > 0) {
            int levelCost = com.mite.content.MiteLevel.experienceLevel(player)
                    - com.mite.content.MiteLevel.experienceLevel(player.totalExperience - cost, player.isCreative());
            lines.add(Component.empty());
            String key = levelCost == 0 ? "container.crafting.qualityCostLessThanOneLevel"
                    : levelCost == 1 ? "container.crafting.qualityCostOneLevel"
                    : "container.crafting.qualityCostMoreThanOneLevel";
            mite$addCraftingHint(lines, key, levelCost);
        } else if (MiteW10CraftingClientRecipes.isReceived()) {
            int[] range = MiteCraftingGate.qualityRange(player, tier, item);
            if (range[1] > range[0]) {
                lines.add(Component.empty());
                mite$addCraftingHint(lines, MiteItemQuality.hasQuality(item)
                        ? "container.crafting.differentQuality" : "container.crafting.differentRunestone");
            }
        }
        cir.setReturnValue(lines);
        var identity = MiteW10CraftingClientContext.recipeIdentity(tier);
        int hints = tier.mite$tooltipState().get();
        boolean synced = (hints & MiteCraftingGate.HINT_READY) != 0;
        String toolMessage = null;
        if (MiteCraftingConditions.upperBodyInWeb(player)) toolMessage = "container.crafting.prevented";
        else if ((hints & MiteCraftingGate.HINT_TOOL_BENCH) != 0) toolMessage = "container.crafting.needsToolBench";
        else if ((hints & MiteCraftingGate.HINT_TOOL_MISSING) != 0) toolMessage = "container.crafting.needsTools";
        else if ((hints & MiteCraftingGate.HINT_TOOL_WEAK) != 0) toolMessage = "container.crafting.needsBetterTools";
        else if (!synced) {
            Float durability = MiteW10CraftingClientContext.toolRequirement(tier, item).durability();
            if (durability != null) {
                int actual = tier.mite$getToolTableTier();
                if (!(menu instanceof CraftingMenu)) toolMessage = "container.crafting.needsToolBench";
                else if (actual < 0) toolMessage = "container.crafting.needsTools";
                else if (durability > actual) toolMessage = "container.crafting.needsBetterTools";
            }
        }
        if (toolMessage != null) {
            if (lines.size() > 1) lines.add(Component.empty());
            lines.add(Component.translatable(toolMessage).withStyle(ChatFormatting.GOLD));
            tier.mite$setResultShownButPrevented(true);
            cir.setReturnValue(lines);
            return;
        }
        if (MiteW10CraftingClientContext.skillsEnabled(player)
                && !MiteCraftingGate.hasSkillsForCraftingResult(player, tier, item)) {
            if (lines.size() > 2) lines.add(Component.empty());
            boolean quality = MiteItemQuality.hasQuality(item)
                    && identity != MiteW10CraftingClientContext.RecipeIdentity.LEATHER_DYE;
            lines.add(Component.literal((quality ? "" : "Requires ")
                    + mite$skillsets(MiteCraftingGate.resultSkillsets(tier, item), !quality))
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else if (item.getItem() instanceof MiteCoinItem coin
                && player.totalExperience < coin.experienceValue() * item.getCount()) {
            lines.add(Component.translatable("container.crafting.requiresExperience").withStyle(ChatFormatting.GOLD));
            tier.mite$setResultShownButPrevented(true);
        } else if (synced ? (hints & MiteCraftingGate.HINT_DAMAGED_COMPONENT) != 0
                : MiteCraftingGate.hasDamagedItem(((AbstractCraftingMenuAccessor) crafting).mite$craftSlots())
                    && !MiteCraftingGate.isRepairResult(item, ((AbstractCraftingMenuAccessor) crafting).mite$craftSlots())) {
            lines.add(Component.translatable("container.crafting.damagedComponent").withStyle(ChatFormatting.GOLD));
            tier.mite$setResultShownButPrevented(true);
        }
        if (synced ? (hints & MiteCraftingGate.HINT_REPAIR_SKILL) != 0
                : tier.mite$getRepairFailureCondition() == 1) {
            lines.add(Component.empty());
            lines.add(Component.translatable("container.repair.insufficientSkill").withStyle(ChatFormatting.GOLD));
        } else if (synced ? (hints & MiteCraftingGate.HINT_REPAIR_ANVIL) != 0
                : tier.mite$getRepairFailureCondition() == 2) {
            lines.add(Component.empty());
            lines.add(Component.translatable("container.repair.needsHarderAnvil").withStyle(ChatFormatting.GOLD));
        }
        cir.setReturnValue(lines);
    }

    @org.spongepowered.asm.mixin.Unique
    private static void mite$addCraftingHint(List<Component> lines, String key, Object... args) {
        // Translator.addToList splits the canonical localization's pipe-delimited lines.
        for (String line : Component.translatable(key, args).getString().split("\\|")) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.ITALIC));
        }
    }

    /** Skill:67-90 keeps canonical inner and outer delimiters, including Java's null text. */
    private static String mite$skillsets(int[] skillsets, boolean professions) {
        StringBuilder result = new StringBuilder();
        if (skillsets != null) for (int skillset : skillsets) {
            if (!result.isEmpty()) result.append(" or ");
            StringBuilder group = new StringBuilder();
            for (MiteSkill skill : MiteSkill.values()) if ((skillset & skill.bit) != 0) {
                if (!group.isEmpty()) group.append(professions ? " / " : " + ");
                group.append(skill.getLocalizedName(professions));
            }
            result.append(group.isEmpty() ? null : group);
        }
        return result.isEmpty() ? null : result.toString();
    }
}
