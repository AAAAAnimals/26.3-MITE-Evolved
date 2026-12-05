package com.mite.content;

import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/** Side bridge for MITEContainerCrafting:62 and wd:157; the client supplies real synced recipes. */
public final class MiteW10CraftingClientContext {
    private static BiFunction<AbstractCraftingMenu, Player, RecipeHolder<CraftingRecipe>> clientRecipes;
    private static BooleanSupplier clientSkills = () -> false;
    private static java.util.function.Function<net.minecraft.resources.Identifier, RecipeIdentity> clientIdentities =
            id -> RecipeIdentity.UNKNOWN;

    /** zw is leather armor dyeing; aaf's two-item repair has no zw recipe instance. */
    public enum RecipeIdentity { UNKNOWN, ORDINARY, LEATHER_DYE }

    private MiteW10CraftingClientContext() { }

    public static void install(BiFunction<AbstractCraftingMenu, Player, RecipeHolder<CraftingRecipe>> recipes,
            BooleanSupplier skills,
            java.util.function.Function<net.minecraft.resources.Identifier, RecipeIdentity> identities) {
        clientRecipes = java.util.Objects.requireNonNull(recipes);
        clientSkills = java.util.Objects.requireNonNull(skills);
        clientIdentities = java.util.Objects.requireNonNull(identities);
    }

    /** awy:209-215 reads CURRENT crafting_result.recipe, not cached result-slot metadata. */
    public static RecipeIdentity recipeIdentity(MiteCraftingTier tier) {
        var recipe = tier.mite$getMatchedRecipe();
        return recipe == null ? RecipeIdentity.UNKNOWN : clientIdentities.apply(recipe.id().identifier());
    }

    public static boolean skillsEnabled(Player player) {
        return player.level() instanceof ServerLevel server
                ? MiteSkillSettings.of(server).skillsEnabled() : clientSkills.getAsBoolean();
    }

    public record ToolRequirement(boolean known, Float durability) { }
    private record PortItem(String kind, int id, String[] materials) { }
    private static final java.util.Map<String, Float> METALS = java.util.Map.of(
            "rusted_iron", 4.0F, "copper", 4.0F, "silver", 4.0F, "gold", 4.0F,
            "iron", 8.0F, "ancient_metal", 16.0F, "mithril", 64.0F, "adamantium", 256.0F);
    private static final java.util.Set<Integer> INGOTS = java.util.Set.of(
            9, 10, 115, 700, 701, 702, 703, 704, 705, 706, 707, 708, 709, 710);
    private static final java.util.Set<Integer> KNIVES = java.util.Set.of(
            767, 794, 795, 796, 797, 798, 799, 800, 801, 947);
    private static final java.util.Map<String, PortItem> PORT_ITEMS = loadPortItems();

    /** The shared canonical table distinguishes item ids from block-item ids. */
    public static Integer canonicalItemId(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof net.minecraft.world.item.BlockItem) return null;
        String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        PortItem item = PORT_ITEMS.get("item:" + key);
        return item == null ? null : item.id;
    }

    /** RecipeHelper:72-109 / awy:173-176. Unknown mappings stay explicitly unknown. */
    public static ToolRequirement toolRequirement(MiteCraftingTier tier,
            net.minecraft.world.item.ItemStack output) {
        String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(output.getItem()).toString();
        String kind = output.getItem() instanceof net.minecraft.world.item.BlockItem ? "block" : "item";
        PortItem item = PORT_ITEMS.get(kind + ":" + key);
        if (item == null) return new ToolRequirement(false, null);
        Float hardest = null;
        for (String material : item.materials) {
            Float durability = METALS.get(material);
            if (durability != null && (hardest == null || durability > hardest)) hardest = durability;
        }
        if (tier.mite$getMatchedRecipe() == null || MiteCraftingGate.isCombineRepair(tier)) {
            return new ToolRequirement(true, hardest);
        }
        if (hardest != null) {
            if ("item".equals(kind) && (INGOTS.contains(item.id) || KNIVES.contains(item.id))) {
                return new ToolRequirement(true, null);
            }
            if (MiteVessels.isVessel(output) && MiteVessels.recipeHasVesselComponent(tier.mite$getMatchedRecipe())) {
                return new ToolRequirement(true, null);
            }
            return new ToolRequirement(true, hardest);
        }
        if ("block".equals(kind) && item.id == 5) return new ToolRequirement(true, 0.5F);
        if ("block".equals(kind) && item.id == 58 && output.getItem() instanceof net.minecraft.world.item.BlockItem block) {
            int metal = MiteToolTable.tierOf(block.getBlock());
            if (metal >= 4) {
                float previous = 0.0F;
                for (float material : new float[]{1.0F, 4.0F, 4.0F, 4.0F, 8.0F, 16.0F, 64.0F, 256.0F}) {
                    if (material < metal && material > previous) previous = material;
                }
                return new ToolRequirement(true, previous == 0.0F ? null : previous);
            }
        }
        return new ToolRequirement(true, null);
    }

    private static java.util.Map<String, PortItem> loadPortItems() {
        java.util.Map<String, String[]> materials = new java.util.HashMap<>();
        for (String line : resourceLines("r196_item_materials.tsv")) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] fields = line.strip().split("\\t", -1);
            if (fields.length >= 5) materials.put(fields[0] + ":" + fields[1], fields[4].split(","));
        }
        java.util.Map<String, PortItem> port = new java.util.HashMap<>();
        java.util.Set<String> ambiguous = new java.util.HashSet<>();
        for (String line : resourceLines("port_to_r196_ids.tsv")) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] fields = line.strip().split("\\t", -1);
            if (fields.length < 3) continue;
            String[] composition = materials.get(fields[1] + ":" + fields[2]);
            if (composition == null) continue;
            String key = fields[1] + ":" + fields[0];
            PortItem candidate = new PortItem(fields[1], Integer.parseInt(fields[2]), composition);
            PortItem previous = port.putIfAbsent(key, candidate);
            if (previous != null && (previous.id != candidate.id
                    || !java.util.Arrays.equals(previous.materials, candidate.materials))) ambiguous.add(key);
        }
        for (String key : ambiguous) port.remove(key);
        return java.util.Map.copyOf(port);
    }

    private static java.util.List<String> resourceLines(String name) {
        try (var stream = MiteW10CraftingClientContext.class.getResourceAsStream("/data/mite/reference/" + name)) {
            return stream == null ? java.util.List.of()
                    : new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList();
        } catch (java.io.IOException exception) {
            throw new java.io.UncheckedIOException(exception);
        }
    }

    /** vl:86-95 / vv:96-105: exact ItemKnife class, not ItemDagger. */
    public static boolean isRecipeForbidden(AbstractCraftingMenu menu, CraftingRecipe recipe) {
        if (!(menu instanceof net.minecraft.world.inventory.CraftingMenu)
                && !(menu instanceof net.minecraft.world.inventory.InventoryMenu)) return false;
        // aah.b() reads the declared output; never assemble or reconstruct a display here.
        net.minecraft.world.item.ItemStackTemplate output;
        if (recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped) output = shaped.result;
        else if (recipe instanceof net.minecraft.world.item.crafting.ShapelessRecipe shapeless) output = shapeless.result;
        else return false;
        if (output == null || output.item().value() instanceof net.minecraft.world.item.BlockItem) return false;
        String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(output.item().value()).toString();
        PortItem item = PORT_ITEMS.get("item:" + key);
        if (item == null || !KNIVES.contains(item.id)) return false;
        for (String material : item.materials) {
            if (METALS.containsKey(material)) return true;
        }
        return false;
    }

    public static RecipeHolder<CraftingRecipe> findRecipe(AbstractCraftingMenu menu, Player player) {
        if (player.level() instanceof ServerLevel server) {
            var manager = server.getServer().getRecipeManager();
            var input = ((com.mite.mixin.AbstractCraftingMenuAccessor) menu).mite$craftSlots().asCraftInput();
            // aaf:367-379: match, reject forbidden candidate, then continue in the same order.
            if (menu instanceof net.minecraft.world.inventory.CraftingMenu
                    || menu instanceof net.minecraft.world.inventory.InventoryMenu) {
                return manager.recipes.getRecipesFor(RecipeType.CRAFTING, input, server)
                        .filter(recipe -> !isRecipeForbidden(menu, recipe.value())).findFirst().orElse(null);
            }
            return manager.getRecipeFor(RecipeType.CRAFTING, input, server).orElse(null);
        }
        return clientRecipes == null ? null : clientRecipes.apply(menu, player);
    }
}
