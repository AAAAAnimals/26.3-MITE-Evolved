package com.mite.content;

import com.mite.mixin.AbstractCraftingMenuAccessor;
import com.mite.player.MitePlayerData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.DyeRecipe;
import net.minecraft.world.item.crafting.MapExtendingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** CraftingResult:1-71 / aaf:297-430. Raw output and ALL metadata travel together. */
public record MiteCraftingResult(ItemStack raw, float difficulty, int[] skillsets,
        MiteQuality qualityOverride, boolean experienceCostExempt, boolean isRepair,
        int consumption, RecipeHolder<CraftingRecipe> recipe, Kind kind) {
    public enum Kind { ORDINARY, COMBINE_REPAIR, LEATHER_REPAIR, LEATHER_DYE }

    public static final MiteCraftingResult EMPTY = new MiteCraftingResult(ItemStack.EMPTY,
            0.0F, null, null, false, false, 1, null, Kind.ORDINARY);

    /** aaf:321 precedes the supplement branch; rejection here must NOT try an ordinary recipe. */
    public static MiteCraftingResult find(AbstractCraftingMenu menu, Player player) {
        CraftingContainer matrix = ((AbstractCraftingMenuAccessor) menu).mite$craftSlots();
        ItemStack[] pair = pair(matrix);
        if (pair != null && combineShape(pair[0], pair[1])) {
            ItemStack first = pair[0];
            ItemStack second = pair[1];
            if (!validCombine(first, second)) return EMPTY;
            float production = MiteCraftingDifficulty.lowestCraftingDifficultyToProduce(first);
            if (aboveRepairQuality(player, first, production) && menu instanceof MiteCraftingTier tier) {
                tier.mite$setRepairFailureCondition(1); // aaf:338-343 retains the result.
            }
            int maximum = first.getMaxDamage();
            int remaining = Math.min((maximum - first.getDamageValue())
                    + (maximum - second.getDamageValue()), maximum);
            ItemStack output = new ItemStack(first.getItem());
            MiteQuality quality = quality(first);
            if (quality != null) MiteQuality.set(output, quality);
            // Host setDamageValue clamps to its CURRENT max; canonical ye:236-247 has no upper clamp.
            output.setDamageValue(maximum - remaining);
            if (first.has(DataComponents.DYED_COLOR)) {
                output.set(DataComponents.DYED_COLOR, first.get(DataComponents.DYED_COLOR));
            }
            // Keep the host's real repair recipe for its unchanged ResultSlot transaction.
            var hostRecipe = MiteW10CraftingClientContext.findRecipe(menu, player);
            return new MiteCraftingResult(output, production / 2.0F,
                    MiteSkillsets.repairSkillsetFor(first), quality, true, true, 1,
                    hostRecipe, Kind.COMBINE_REPAIR);
        }
        if (pair != null && supplementShape(pair[0], pair[1])) {
            ItemStack armor = material(pair[0]) ? pair[1] : pair[0];
            ItemStack material = material(pair[0]) ? pair[0] : pair[1];
            MiteQuality quality = quality(armor);
            float production = MiteCraftingDifficulty.lowestCraftingDifficultyToProduce(armor);
            if (aboveRepairQuality(player, armor, production)) return EMPTY; // aaf:394-402: no failure=1.
            int[] repair = leatherRepair(armor.getMaxDamage(), MiteRepairCost.repairCost(armor),
                    armor.getDamageValue(), material.getCount());
            ItemStack output = armor.copy(); // ye:395-403: preserve quality and all tags.
            output.setDamageValue(repair[1]);
            return new MiteCraftingResult(output, repair[0] * 50,
                    MiteSkillsets.repairSkillsetFor(armor), quality, true, true,
                    repair[0], null, Kind.LEATHER_REPAIR);
        }

        // aaf:23 / zw:9-101: strict R196 leather+dye domain, independent of modern dye tags.
        MiteCraftingResult dye = leatherDye(matrix);
        if (dye != EMPTY) {
            var hostRecipe = MiteW10CraftingClientContext.findRecipe(menu, player);
            if (hostRecipe != null && hostRecipe.value() instanceof DyeRecipe) {
                // Retain the real host transaction when a legal modern dye recipe exists.
                return new MiteCraftingResult(dye.raw(), dye.difficulty(), dye.skillsets(),
                        dye.qualityOverride(), dye.experienceCostExempt(), dye.isRepair(),
                        dye.consumption(), hostRecipe, dye.kind());
            }
            return dye; // Four legacy aliases can match without a host RecipeHolder.
        }
        var recipe = MiteW10CraftingClientContext.findRecipe(menu, player);
        if (recipe == null) return EMPTY;
        if (recipe.value() instanceof DyeRecipe) {
            for (ItemStack stack : matrix.getItems()) {
                if (leatherArmor(stack)) return EMPTY; // Do not widen the R196 dye domain via host tags.
            }
        }
        ItemStack raw = recipe.value().assemble(matrix.asCraftInput());
        if (raw.isEmpty()) return EMPTY;
        int[] skills = recipe.value() instanceof MapExtendingRecipe
                ? new int[]{MiteSkill.FINE_ARTS.bit} : MiteSkillsets.defaultSkillsetFor(raw);
        return new MiteCraftingResult(raw,
                MiteCraftingDifficulty.recipeDifficulty(recipe.id().identifier().toString(), matrix),
                skills, null, false, false, 1, recipe, Kind.ORDINARY);
    }

    /** rz:5-21; palette index = ann.j_(xl subtype). Values must remain float literals. */
    private static final float[][] R196_DYE_COLORS = {
            {1.0F, 1.0F, 1.0F}, {0.85F, 0.5F, 0.2F}, {0.7F, 0.3F, 0.85F},
            {0.4F, 0.6F, 0.85F}, {0.9F, 0.9F, 0.2F}, {0.5F, 0.8F, 0.1F},
            {0.95F, 0.5F, 0.65F}, {0.3F, 0.3F, 0.3F}, {0.6F, 0.6F, 0.6F},
            {0.3F, 0.5F, 0.6F}, {0.5F, 0.25F, 0.7F}, {0.2F, 0.3F, 0.7F},
            {0.4F, 0.3F, 0.2F}, {0.4F, 0.5F, 0.2F}, {0.6F, 0.2F, 0.2F},
            {0.1F, 0.1F, 0.1F}
    };

    /** xl:4-30, ann:29-30. Four old subtype aliases replace removed modern white/blue/brown/black dyes. */
    private static int dyeIndex(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) return -1;
        return switch (id.toString()) {
            case "minecraft:bone_meal" -> 0;
            case "minecraft:orange_dye" -> 1;
            case "minecraft:magenta_dye" -> 2;
            case "minecraft:light_blue_dye" -> 3;
            case "minecraft:yellow_dye" -> 4;
            case "minecraft:lime_dye" -> 5;
            case "minecraft:pink_dye" -> 6;
            case "minecraft:gray_dye" -> 7;
            case "minecraft:light_gray_dye" -> 8;
            case "minecraft:cyan_dye" -> 9;
            case "minecraft:purple_dye" -> 10;
            case "minecraft:lapis_lazuli" -> 11;
            case "minecraft:cocoa_beans" -> 12;
            case "minecraft:green_dye" -> 13;
            case "minecraft:red_dye" -> 14;
            case "minecraft:ink_sac" -> 15;
            default -> -1;
        };
    }

    /** zw:9-101: matching first, then preserve slot order and every float/int cast in getCraftingResult. */
    private static MiteCraftingResult leatherDye(CraftingContainer matrix) {
        int armors = 0;
        int dyes = 0;
        for (ItemStack stack : matrix.getItems()) {
            if (stack.isEmpty()) continue;
            if (leatherArmor(stack)) armors++;
            else if (dyeIndex(stack) < 0) return EMPTY;
            else dyes++;
        }
        if (armors != 1 || dyes == 0) return EMPTY;
        ItemStack output = ItemStack.EMPTY;
        MiteQuality qualityOverride = null;
        int[] total = new int[3];
        int intensity = 0;
        int samples = 0;
        for (ItemStack stack : matrix.getItems()) {
            if (stack.isEmpty()) continue;
            if (leatherArmor(stack)) {
                qualityOverride = quality(stack); // zw:54 precedes copy, including lazy default quality.
                output = stack.copyWithCount(1);
                var oldColor = output.get(DataComponents.DYED_COLOR);
                if (oldColor != null) {
                    int rgb = oldColor.rgb();
                    float red = (rgb >> 16 & 0xFF) / 255.0F;
                    float green = (rgb >> 8 & 0xFF) / 255.0F;
                    float blue = (rgb & 0xFF) / 255.0F;
                    intensity = (int) (intensity + Math.max(red, Math.max(green, blue)) * 255.0F);
                    total[0] = (int) (total[0] + red * 255.0F);
                    total[1] = (int) (total[1] + green * 255.0F);
                    total[2] = (int) (total[2] + blue * 255.0F);
                    samples++;
                }
            } else {
                float[] color = R196_DYE_COLORS[dyeIndex(stack)];
                int red = (int) (color[0] * 255.0F);
                int green = (int) (color[1] * 255.0F);
                int blue = (int) (color[2] * 255.0F);
                intensity += Math.max(red, Math.max(green, blue));
                total[0] += red;
                total[1] += green;
                total[2] += blue;
                samples++;
            }
        }
        int red = total[0] / samples;
        int green = total[1] / samples;
        int blue = total[2] / samples;
        float averageIntensity = (float) intensity / samples;
        float maximum = Math.max(red, Math.max(green, blue));
        red = (int) (red * averageIntensity / maximum);
        green = (int) (green * averageIntensity / maximum);
        blue = (int) (blue * averageIntensity / maximum);
        int rgb = (red << 8) + green;
        rgb = (rgb << 8) + blue;
        output.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
        return new MiteCraftingResult(output, 100.0F, new int[]{MiteSkill.FINE_ARTS.bit},
                qualityOverride, true, false, 1, null, Kind.LEATHER_DYE);
    }

    /** aaf:405-421: retain int division, ceil, undo over-repair, THEN cap to material count. */
    public static int[] leatherRepair(int maxDamage, int repairCost, int damage, int materialCount) {
        int perMaterial = maxDamage / repairCost;
        int consumption = damage / perMaterial;
        if (damage % perMaterial != 0) consumption++;
        if (consumption > 1 && consumption * perMaterial > damage) consumption--;
        if (consumption > materialCount) consumption = materialCount;
        int after = Math.max(damage - consumption * perMaterial, 0);
        return new int[]{consumption, after};
    }

    /** Used by the legacy tooltip API; this checks actual repair branches, never output shape alone. */
    public static boolean hasRepairInputs(ItemStack output, CraftingContainer matrix) {
        ItemStack[] pair = pair(matrix);
        if (output.isEmpty() || pair == null) return false;
        if (combineShape(pair[0], pair[1])) {
            return output.is(pair[0].getItem()) && validCombine(pair[0], pair[1]);
        }
        if (!supplementShape(pair[0], pair[1])) return false;
        return output.is((material(pair[0]) ? pair[1] : pair[0]).getItem());
    }

    private static ItemStack[] pair(CraftingContainer matrix) {
        ItemStack first = ItemStack.EMPTY;
        ItemStack second = ItemStack.EMPTY;
        int count = 0;
        for (ItemStack stack : matrix.getItems()) {
            if (stack.isEmpty()) continue;
            if (count == 0) first = stack;
            else if (count == 1) second = stack;
            count++;
        }
        return count == 2 ? new ItemStack[]{first, second} : null;
    }

    private static boolean combineShape(ItemStack first, ItemStack second) {
        return first.is(second.getItem()) && first.getCount() == 1 && second.getCount() == 1
                && first.isDamageableItem();
    }

    private static boolean validCombine(ItemStack first, ItemStack second) {
        if (first.getDamageValue() == 0 || second.getDamageValue() == 0) return false;
        if (quality(first) != quality(second)) return false;
        if (!EnchantmentHelper.getEnchantmentsForCrafting(first).isEmpty()
                || !EnchantmentHelper.getEnchantmentsForCrafting(second).isEmpty()) return false;
        boolean dyed = first.has(DataComponents.DYED_COLOR);
        return dyed == second.has(DataComponents.DYED_COLOR)
                && (!dyed || first.get(DataComponents.DYED_COLOR).equals(second.get(DataComponents.DYED_COLOR)));
    }

    private static boolean supplementShape(ItemStack first, ItemStack second) {
        return (material(first) && damagedLeather(second)) || (material(second) && damagedLeather(first));
    }

    private static boolean damagedLeather(ItemStack stack) {
        return leatherArmor(stack) && stack.getCount() == 1 && stack.isDamageableItem()
                && stack.getDamageValue() != 0;
    }

    private static boolean leatherArmor(ItemStack stack) {
        return stack.is(Items.LEATHER_HELMET) || stack.is(Items.LEATHER_CHESTPLATE)
                || stack.is(Items.LEATHER_LEGGINGS) || stack.is(Items.LEATHER_BOOTS);
    }

    private static boolean material(ItemStack stack) {
        return stack.is(Items.STRING) || mite$isId(BuiltInRegistries.ITEM.getKey(stack.getItem()), "mite", "sinew");
    }

    private static boolean mite$isId(net.minecraft.resources.Identifier id, String ns, String path) { // OPT-15
        return id != null && id.getNamespace().equals(ns) && id.getPath().equals(path);
    }

    /** ye:1049-1055 / yc:1356-1358 lazily writes min(maxQuality, average). */
    private static MiteQuality quality(ItemStack stack) {
        if (!MiteItemQuality.hasQuality(stack)) return null;
        MiteQuality quality = MiteQuality.of(stack);
        if (quality == null) {
            quality = MiteQuality.getLowest(MiteItemQuality.maxQuality(stack), MiteQuality.AVERAGE);
            MiteQuality.set(stack, quality);
        }
        return quality;
    }

    private static boolean aboveRepairQuality(Player player, ItemStack stack, float productionDifficulty) {
        if (!MiteItemQuality.hasQuality(stack) || !(player instanceof MitePlayerData data)) return false;
        return quality(stack).isHigherThan(MiteCraftingQuality.getMaxCraftingQuality(data,
                MiteW10CraftingClientContext.skillsEnabled(player), player.totalExperience,
                MiteLevel.experienceLevel(player), productionDifficulty,
                MiteItemQuality.maxQuality(stack), MiteSkillsets.repairSkillsetFor(stack)));
    }
}
