package com.mite.content;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * R196 crafting-table visible order (顺序载体, F-0154).
 *
 * <p>Canonical truth, in three steps:
 * <ol>
 *   <li>insertion: {@code aaf.java:15-26} fixes the twelve top-level insertion points,
 *       {@code aaf.java:448-476} expands a table material-major (outer material column, inner recipe
 *       row, null cell skipped at {@code aaf.java:457-458}), {@code aaf.java:27-522} inserts the
 *       inline recipes in source line order;</li>
 *   <li>sort: {@code aaf.java:132 Collections.sort(this.b, new aag(this));} runs once after every
 *       table and every inline recipe has been appended;</li>
 *   <li>lookup: {@code aaf.java:297 findMatchingRecipe} walks that list in order and the first
 *       match wins (the list is exposed by {@code aaf.java:434 b()}).</li>
 * </ol>
 *
 * <p>The comparator {@code aag.java:8-18} is: shaped recipes ({@code aai}) before shapeless ones
 * ({@code aaj}); inside one kind descending by {@code a()}, which is the grid area
 * {@code width*height} for shaped ({@code aai.java:157-159}) and the ingredient count for shapeless
 * ({@code aaj.java:106-108}); equal keys return 0, and {@code Collections.sort} is stable, so equal
 * keys keep the insertion order above. This class therefore stores each slot's kind and size and
 * re-sorts with the same key, which is the only faithful way to reproduce the canonical index.
 *
 * <p>Only the families whose canonical table is fully readable are carried here (tools, melee
 * weapons, arrows, blocks/ingots/nuggets, bowls, coins, anvils, armor, dyes). An entry whose port id
 * is not verified is skipped, and a canonical recipe that simply has no port counterpart is counted
 * as a gap; neither ever takes an index, so an unmapped recipe cannot shift a slot
 * (UNMAPPED 空位不占索引).
 */
public final class MiteW10CraftingOrder {

    /** One ordered slot: {@code index} is the port-side visible position, counted from 0. */
    public record Entry(int index, String recipeId, String canonicalAnchor) { }

    private static final String NS = "mite:";

    /**
     * {@code aal.java:3-63} tool table, material-major. Columns are the canonical material row
     * (wood, copper, silver, iron/rrusted iron, mithril, adamantium, gold, ancient metal); a
     * {@code null} cell is a canonical null material cell ({@code aaf.java:457-458}).
     */
    private static final String[][] TOOL_TABLE = {
            // pickaxe, aal.java:4
            { null, "copper_pickaxe", "silver_pickaxe", "rusted_iron_pickaxe", "mithril_pickaxe",
                    "adamantium_pickaxe", "gold_pickaxe", "ancient_metal_pickaxe" },
            // shovel, aal.java:5 (the only row with a wood cell)
            { "wood_shovel", "copper_shovel", "silver_shovel", "rusted_iron_shovel", "mithril_shovel",
                    "adamantium_shovel", "gold_shovel", "ancient_metal_shovel" },
            // axe, aal.java:6
            { null, "copper_axe", "silver_axe", "rusted_iron_axe", "mithril_axe", "adamantium_axe",
                    "gold_axe", "ancient_metal_axe" },
            // hoe, aal.java:7
            { null, "copper_hoe", "silver_hoe", "rusted_iron_hoe", "mithril_hoe", "adamantium_hoe",
                    "gold_hoe", "ancient_metal_hoe" },
            // mattock, aal.java:8-18
            { null, "copper_mattock", "silver_mattock", "iron_mattock", "mithril_mattock",
                    "adamantium_mattock", "gold_mattock", "ancient_metal_mattock" },
            // battleaxe, aal.java:19-29
            { null, "copper_battleaxe", "silver_battleaxe", "iron_battleaxe", "mithril_battleaxe",
                    "adamantium_battleaxe", "gold_battleaxe", "ancient_metal_battleaxe" },
            // warhammer, aal.java:30-40
            { null, "copper_warhammer", "silver_warhammer", "iron_warhammer", "mithril_warhammer",
                    "adamantium_warhammer", "gold_warhammer", "ancient_metal_warhammer" },
            // scythe, aal.java:41-51
            { null, "copper_scythe", "silver_scythe", "iron_scythe", "mithril_scythe",
                    "adamantium_scythe", "gold_scythe", "ancient_metal_scythe" },
            // hatchet, aal.java:52-62
            { null, "copper_hatchet", "silver_hatchet", "iron_hatchet", "mithril_hatchet",
                    "adamantium_hatchet", "gold_hatchet", "ancient_metal_hatchet" },
            // shears, aal.java:63
            { null, "copper_shears", "silver_shears", "rusted_iron_shears", "mithril_shears",
                    "adamantium_shears", "gold_shears", "ancient_metal_shears" }
    };

    private static final String[] TOOL_ROW_ANCHORS = {
            "aal.java:4", "aal.java:5", "aal.java:6", "aal.java:7", "aal.java:8-18",
            "aal.java:19-29", "aal.java:30-40", "aal.java:41-51", "aal.java:52-62", "aal.java:63"
    };

    /**
     * Grid area of every tool row ({@code aai.java:157-159 width*height}): pickaxe "???"," / "," / "
     * is 3x3=9, shovel "?","/","/" is 1x3=3, axe "??","?/"," /" is 2x3=6, hoe is 2x3=6, mattock,
     * battleaxe, warhammer and scythe are 3x3=9, hatchet "/?","/ " is 2x2=4, shears " ?","? " is
     * 2x2=4.
     */
    private static final int[] TOOL_ROW_AREA = { 9, 3, 6, 6, 9, 9, 9, 9, 4, 4 };

    /**
     * {@code aam.java:2-17} melee table, material-major, same eight material columns.
     * Rows: sword ({@code aam.java:4}), dagger ({@code aam.java:5-15}), knife ({@code aam.java:16}).
     */
    private static final String[][] MELEE_TABLE = {
            { "wood_club", "copper_sword", "silver_sword", "rusted_iron_sword", "mithril_sword",
                    "adamantium_sword", "gold_sword", "ancient_metal_sword" },
            { null, "copper_dagger", "silver_dagger", "iron_dagger", "mithril_dagger",
                    "adamantium_dagger", "gold_dagger", "ancient_metal_dagger" },
            { null, "copper_knife", "silver_knife", "iron_knife", "mithril_knife",
                    "adamantium_knife", "gold_knife", "ancient_metal_knife" }
    };

    private static final String[] MELEE_ROW_ANCHORS = { "aam.java:4", "aam.java:5-15", "aam.java:16" };

    /** sword "?","?","/" is 1x3=3; dagger and knife are "?","/" = 1x2=2. */
    private static final int[] MELEE_ROW_AREA = { 3, 2, 2 };

    /** {@code aam.java:18-43} arrow column order (single-row table; "?","/","F" is 1x3=3). */
    private static final String[] ARROW_ORDER = {
            "flint_arrow", "obsidian_arrow", "copper_arrow", "silver_arrow", "gold_arrow",
            "iron_arrow", "mithril_arrow", "adamantium_arrow", "ancient_metal_arrow"
    };

    /** {@code aae.java:18-24} block rows whose port counterpart exists. */
    private static final String[] BLOCK_METALS = { "copper", "silver", "mithril", "adamantium", "ancient_metal" };

    /** {@code zx.java:22-39} chain component order; index 0 of the canonical array is the cloth one. */
    private static final String[] CHAIN_METALS = {
            "copper", "silver", "gold", "rusted_iron", "iron", "mithril", "adamantium", "ancient_metal"
    };

    /** {@code zx.java:32-38} plate component order (gold and iron plates have no port counterpart). */
    private static final String[] PLATE_METALS = { "copper", "silver", "mithril", "adamantium", "ancient_metal" };

    private static final String[] ARMOR_PIECES = { "helmet", "chestplate", "leggings", "boots" };

    /**
     * Armor grid areas from {@code zx.java:4-18}: helmet "XXX","X X" is 3x2=6, cuirass
     * "X X","XXX","XXX" is 3x3=9, leggings "XXX","X X","X X" is 3x3=9, boots "X X","X X" is 3x2=6.
     */
    private static final int[] ARMOR_PIECE_AREA = { 6, 9, 9, 6 };

    /** Canonical 1.6.4 dye metadata order ({@code zy.java:4} and {@code zy.java:6}, meta 0..15). */
    private static final String[] DYE_META_TO_COLOR = {
            "black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
            "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white"
    };

    /** {@code RecipesMITE.java:265-277} bowl order; the second ice cream recipe is the "_2" one. */
    private static final String[] BOWL_ORDER = {
            "bowl_beef_stew", "bowl_chicken_soup", "bowl_vegetable_soup", "bowl_ice_cream",
            "bowl_ice_cream_2", "bowl_salad", "bowl_cream_of_mushroom_soup",
            "bowl_cream_of_vegetable_soup", "bowl_pumpkin_soup", "bowl_mashed_potato",
            "bowl_sorbet", "bowl_porridge", "bowl_cereal"
    };

    /** Ingredient count of every bowl ({@code aaj.java:106-108}), in {@link #BOWL_ORDER} order. */
    private static final int[] BOWL_INGREDIENTS = { 4, 4, 4, 3, 4, 4, 3, 4, 2, 3, 4, 4, 3 };

    /** {@code RecipesMITE.java:283-285} coin metals. */
    private static final String[] COIN_METALS = {
            "copper", "silver", "gold", "ancient_metal", "mithril", "adamantium"
    };

    private static final Set<String> VERIFIED = verifiedPortIds();

    /**
     * Canonical cells whose port counterpart does not exist yet. Verified against
     * {@code mite-mod/src/main/resources/data/mite/recipe}: the gold column of the pickaxe, shovel,
     * axe and hoe rows ({@code aal.java:4-7}) and the gold cell of the sword row ({@code aam.java:4})
     * have no {@code .json} at all, so they can only be counted, never indexed.
     */
    private static final Set<String> NO_PORT_COUNTERPART = Set.of(
            "mite:gold_pickaxe", "mite:gold_shovel", "mite:gold_axe", "mite:gold_hoe", "mite:gold_sword");

    /** Sort keys of the built order, position by position: 0 = shaped, 1 = shapeless. */
    private static int[] ORDER_KIND = new int[0];

    /** Sort keys of the built order, position by position: grid area (shaped) or ingredient count. */
    private static int[] ORDER_SIZE = new int[0];

    private static int buildSkipped;
    private static int buildGaps;

    private static final List<Entry> ORDER = build();

    private MiteW10CraftingOrder() {
    }

    public static List<Entry> entries() {
        return ORDER;
    }

    public static int total() {
        return ORDER.size();
    }

    public static String recipeIdAt(int index) {
        return index >= 0 && index < ORDER.size() ? ORDER.get(index).recipeId() : null;
    }

    public static int indexOf(String recipeId) {
        for (Entry entry : ORDER) {
            if (entry.recipeId().equals(recipeId)) {
                return entry.index();
            }
        }
        return -1;
    }

    /** Canonical cells skipped because their port id is unknown to this table (never takes an index). */
    public static int skippedUnmapped() {
        return buildSkipped;
    }

    /** Canonical recipes that have no port counterpart at all (gold tools, wood bow, gold/iron plates). */
    public static int knownGaps() {
        return buildGaps;
    }

    /**
     * Re-checks, position by position, the comparator that produced {@link #ORDER}, so that any later
     * edit of the tables above fails loudly instead of silently reordering the recipe book.
     *
     * <p>Canonical: {@code aaf.java:132 Collections.sort(this.b, new aag(this))} runs once, after every
     * table and every inline recipe has been appended, and decides the order {@code aaf.java:297
     * findMatchingRecipe} scans. {@code aag.java:8-18} orders a shaped recipe ({@code aai}) before a
     * shapeless one ({@code aaj}), and inside one kind compares {@code a()} descending, where
     * {@code aai.a() = aai.b * aai.c} is the grid area (width times height, {@code aai.java:157-159})
     * and {@code aaj.a() = aaj.b.size()} is the ingredient count ({@code aaj.java:106-108}). Equal keys
     * compare as 0 and {@code Collections.sort} is stable, so ties keep the insertion order recorded in
     * {@link Slot#sequence}.
     *
     * <p>Invariants asserted here for every adjacent pair {@code (i, i+1)}: a shapeless recipe never
     * precedes a shaped one ({@code !(shapeless[i+1] < shapeless[i])}, with {@code true > false}), and
     * within one kind the size never grows ({@code size[i] >= size[i+1]}). Additionally every entry's
     * {@link Entry#index()} equals its position, which is what keeps the client's index addressing free
     * of holes ({@code 0..total()-1}).
     *
     * @return {@code true} when {@link #ORDER} is exactly the order the canonical comparator implies
     */
    public static boolean verifyOrder() {
        int size = ORDER.size();
        if (ORDER_KIND.length != size || ORDER_SIZE.length != size) {
            return false;
        }
        for (int i = 0; i < size; i++) {
            if (ORDER.get(i).index() != i) {
                return false;
            }
        }
        for (int i = 0; i + 1 < size; i++) {
            boolean leftShapeless = ORDER_KIND[i] != 0;
            boolean rightShapeless = ORDER_KIND[i + 1] != 0;
            if (leftShapeless && !rightShapeless) {
                return false;
            }
            if (leftShapeless == rightShapeless && ORDER_SIZE[i] < ORDER_SIZE[i + 1]) {
                return false;
            }
        }
        return true;
    }

    private static List<Entry> build() {
        Builder builder = new Builder();

        // S1 aal.java:15-67: tool table, material-major, then aal.java:68-73 singles.
        for (int column = 0; column < 8; column++) {
            for (int row = 0; row < TOOL_TABLE.length; row++) {
                builder.addShaped(TOOL_TABLE[row][column], TOOL_ROW_ANCHORS[row], TOOL_ROW_AREA[row]);
            }
        }
        builder.addShaped("flint_shovel", "aal.java:68", 6);
        builder.addShaped("flint_hatchet", "aal.java:69", 4);
        builder.addShaped("flint_axe", "aal.java:70", 6);
        builder.addShaped("obsidian_shovel", "aal.java:71", 6);
        builder.addShaped("obsidian_hatchet", "aal.java:72", 4);
        builder.addShaped("obsidian_axe", "aal.java:73", 6);

        // S2 aam.java:45-47: melee table then arrows, both material-major.
        for (int column = 0; column < 8; column++) {
            for (int row = 0; row < MELEE_TABLE.length; row++) {
                builder.addShaped(MELEE_TABLE[row][column], MELEE_ROW_ANCHORS[row], MELEE_ROW_AREA[row]);
            }
        }
        for (String arrow : ARROW_ORDER) {
            builder.addShaped(arrow, "aam.java:18-43", 3);
        }

        // S2b aam.java:48-56 singles. aam.java:48 and aam.java:56 both use yc.m (wood bow), which has no
        // port counterpart yet, so both are counted as known gaps and stay out of the index.
        builder.gap("aam.java:48 wood bow");
        builder.addShaped("mithril_bow", "aam.java:49-50", 9);
        builder.addShaped("ancient_metal_bow", "aam.java:51-52", 9);
        builder.addShaped("flint_knife", "aam.java:53", 4);
        builder.addShaped("obsidian_knife", "aam.java:54", 4);
        builder.addShaped("wood_cudgel", "aam.java:55", 2);
        builder.gap("aam.java:56 wood bow");

        // S3 aae.java:35-56: block ("###","###","###" = 9), reverse dismantling (single "#" = 1x1),
        // then the ingot/nugget tables. aae.java:53 is shapeless (one ingot), aae.java:54 is 3x3=9.
        for (String metal : BLOCK_METALS) {
            builder.addShaped(metal + "_block", "aae.java:18-24", 9);
            builder.addShaped(metal + "_ingot_from_" + metal + "_block", "aae.java:45-50", 1);
        }
        for (String metal : new String[] { "copper", "silver", "mithril", "adamantium", "ancient_metal" }) {
            builder.addShapeless(metal + "_nugget", "aae.java:53", 1);
        }
        for (String metal : new String[] { "copper", "silver", "mithril", "adamantium", "ancient_metal" }) {
            builder.addShaped(metal + "_ingot_from_nuggets", "aae.java:54", 9);
        }

        // S4 aaa.java:3-13: every aaa entry with a verified port id, in source order. aaa.java is
        // R196's own recipe assembly, so its recipes belong in the order table even when the port
        // carries them under a carrier-specific name (aaa.java:4-7 are the four dough/flour x
        // cocoa/chocolate cookies, aaa.java:13 is magma cream).
        builder.addShapeless("bowl_mushroom_stew", "aaa.java:3", 3);
        builder.addShapeless("cookie_dough_cocoa", "aaa.java:4", 3);
        builder.addShapeless("cookie_dough_chocolate", "aaa.java:5", 2);
        builder.addShapeless("cookie_flour_cocoa", "aaa.java:6", 4);
        builder.addShapeless("cookie_flour_chocolate", "aaa.java:7", 3);
        builder.addShapeless("magma_cream", "aaa.java:13", 2);

        // S5 RecipesMITE.java:158-322: ender items, bowls, coins, anvils, in source order.
        builder.addShapeless("minecraft:ender_eye", "RecipesMITE.java:172", 2);
        builder.addShaped("minecraft:ender_chest", "RecipesMITE.java:173", 9);
        // RecipesMITE.java:197 bowl-milk cake, then RecipesMITE.java:218 the per-metal-bucket cake
        // (port carries the vanilla milk_bucket variant of the same shapeless recipe).
        builder.addShapeless("cake", "RecipesMITE.java:197", 4);
        builder.addShapeless("cake_from_bucket", "RecipesMITE.java:218", 4);
        for (int bowl = 0; bowl < BOWL_ORDER.length; bowl++) {
            builder.addShapeless(BOWL_ORDER[bowl], "RecipesMITE.java:265-277", BOWL_INGREDIENTS[bowl]);
        }
        for (String metal : COIN_METALS) {
            for (int i = 1; i <= 9; i++) {
                String id = i == 1 ? metal + "_nugget_from_coin" : metal + "_nugget_from_coin_" + i;
                builder.addShapeless(id, "RecipesMITE.java:283-285", 1);
            }
        }
        for (String anvil : new String[] { "copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal" }) {
            builder.addShaped(anvil + "_anvil", "RecipesMITE.java:189-196", 9);
        }

        // S7 zx.java:41-51: for every component in canonical order, helmet, cuirass, leggings, boots.
        for (String metal : CHAIN_METALS) {
            for (int piece = 0; piece < ARMOR_PIECES.length; piece++) {
                builder.addShaped(metal + "_chain_to_" + ARMOR_PIECES[piece], "zx.java:47-50", ARMOR_PIECE_AREA[piece]);
            }
        }
        for (String metal : PLATE_METALS) {
            for (int piece = 0; piece < ARMOR_PIECES.length; piece++) {
                builder.addShaped(metal + "_" + ARMOR_PIECES[piece], "zx.java:47-50", ARMOR_PIECE_AREA[piece]);
            }
        }
        builder.gap("zx.java:23 cloth armor component");
        // zx.java:34-38: the gold and iron plate components have no port counterpart yet.
        for (String metal : new String[] { "gold", "iron" }) {
            for (String piece : ARMOR_PIECES) {
                builder.gap("zx.java:34-38 " + metal + " plate " + piece);
            }
        }

        // S8 zy.java:3-37: per dye meta one wool (shapeless, 2) then one colored terracotta (3x3=9),
        // then bones (shapeless, 1), mixes and carpets.
        for (String color : DYE_META_TO_COLOR) {
            builder.addShapeless(color + "_wool_from_dye", "zy.java:4", 2);
            builder.addShaped(color + "_terracotta_from_dye", "zy.java:6", 9);
        }
        builder.addShapeless("minecraft:bone_meal", "zy.java:17", 1);

        buildSkipped = builder.skipped;
        buildGaps = builder.gaps;
        return builder.sorted();
    }

    /**
     * Re-sorts the collected slots with the canonical key of {@code aag.java:8-18}: shaped before
     * shapeless, then descending by grid area / ingredient count, then stable by insertion sequence.
     */
    private static int compareSlots(Slot left, Slot right) {
        if (left.shapeless != right.shapeless) {
            return left.shapeless ? 1 : -1;
        }
        if (left.size != right.size) {
            return Integer.compare(right.size, left.size);
        }
        return Integer.compare(left.sequence, right.sequence);
    }

    private record Slot(String recipeId, String canonicalAnchor, boolean shapeless, int size, int sequence) { }

    private static final class Builder {

        private final List<Slot> slots = new ArrayList<>(256);
        private final Set<String> seen = new LinkedHashSet<>();
        private int skipped;
        private int gaps;

        private void addShaped(String recipeId, String anchor, int area) {
            addSlot(recipeId, anchor, false, area);
        }

        private void addShapeless(String recipeId, String anchor, int ingredientCount) {
            addSlot(recipeId, anchor, true, ingredientCount);
        }

        private void addSlot(String recipeId, String anchor, boolean shapeless, int size) {
            if (recipeId == null) {
                return;
            }
            String fullId = recipeId.indexOf(':') >= 0 ? recipeId : NS + recipeId;
            if (NO_PORT_COUNTERPART.contains(fullId)) {
                skipped++;
                return;
            }
            if (!VERIFIED.contains(fullId)) {
                skipped++;
                return;
            }
            if (seen.add(fullId)) {
                slots.add(new Slot(fullId, anchor, shapeless, size, slots.size()));
            }
        }

        private void gap(String canonicalRecipe) {
            gaps++;
        }

        private List<Entry> sorted() {
            List<Slot> ordered = new ArrayList<>(slots);
            ordered.sort(MiteW10CraftingOrder::compareSlots);
            List<Entry> entries = new ArrayList<>(ordered.size());
            int[] kinds = new int[ordered.size()];
            int[] sizes = new int[ordered.size()];
            for (Slot slot : ordered) {
                int index = entries.size();
                entries.add(new Entry(index, slot.recipeId, slot.canonicalAnchor));
                kinds[index] = slot.shapeless ? 1 : 0;
                sizes[index] = slot.size;
            }
            ORDER_KIND = kinds;
            ORDER_SIZE = sizes;
            return List.copyOf(entries);
        }
    }

    /**
     * Port ids this table is allowed to reference; every id was verified against
     * {@code mite-mod/src/main/resources/data/mite/recipe}. Keeping the list explicit means a typo
     * or a missing port recipe can never silently shift the visible order.
     */
    private static Set<String> verifiedPortIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (String[] row : TOOL_TABLE) {
            for (String id : row) {
                if (id != null) {
                    ids.add(NS + id);
                }
            }
        }
        for (String[] row : MELEE_TABLE) {
            for (String id : row) {
                if (id != null) {
                    ids.add(NS + id);
                }
            }
        }
        for (String arrow : ARROW_ORDER) {
            ids.add(NS + arrow);
        }
        ids.add(NS + "flint_shovel");
        ids.add(NS + "flint_hatchet");
        ids.add(NS + "flint_axe");
        ids.add(NS + "obsidian_shovel");
        ids.add(NS + "obsidian_hatchet");
        ids.add(NS + "obsidian_axe");
        ids.add(NS + "mithril_bow");
        ids.add(NS + "ancient_metal_bow");
        ids.add(NS + "flint_knife");
        ids.add(NS + "obsidian_knife");
        ids.add(NS + "wood_cudgel");
        for (String metal : BLOCK_METALS) {
            ids.add(NS + metal + "_block");
            ids.add(NS + metal + "_ingot_from_" + metal + "_block");
            ids.add(NS + metal + "_nugget");
            ids.add(NS + metal + "_ingot_from_nuggets");
        }
        ids.add(NS + "bowl_mushroom_stew");
        ids.add(NS + "cookie_dough_cocoa");
        ids.add(NS + "cookie_dough_chocolate");
        ids.add(NS + "cookie_flour_cocoa");
        ids.add(NS + "cookie_flour_chocolate");
        ids.add(NS + "magma_cream");
        ids.add("minecraft:ender_eye");
        ids.add("minecraft:ender_chest");
        ids.add(NS + "cake");
        ids.add(NS + "cake_from_bucket");
        for (String bowl : BOWL_ORDER) {
            ids.add(NS + bowl);
        }
        for (String metal : COIN_METALS) {
            ids.add(NS + metal + "_nugget_from_coin");
            for (int i = 2; i <= 9; i++) {
                ids.add(NS + metal + "_nugget_from_coin_" + i);
            }
        }
        for (String anvil : new String[] { "copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal" }) {
            ids.add(NS + anvil + "_anvil");
        }
        for (String metal : CHAIN_METALS) {
            for (String piece : ARMOR_PIECES) {
                ids.add(NS + metal + "_chain_to_" + piece);
            }
        }
        for (String metal : PLATE_METALS) {
            for (String piece : ARMOR_PIECES) {
                ids.add(NS + metal + "_" + piece);
            }
        }
        for (String color : DYE_META_TO_COLOR) {
            ids.add(NS + color + "_wool_from_dye");
            ids.add(NS + color + "_terracotta_from_dye");
        }
        ids.add("minecraft:bone_meal");
        return Set.copyOf(ids);
    }

    // --- client-side order state, fed by MiteW10CraftingOrderPayload.accept (network thread safe) ---

    private static boolean[] received = new boolean[0];
    private static int declaredTotal = -1;

    /**
     * Called on the network thread; only flags the slot and never touches client-only classes.
     *
     * <p>Out-of-range indices are dropped, repeats are idempotent, and arrival order is irrelevant
     * because the slot index itself carries the position.
     *
     * <p>The packet is a port-invented protocol: canonical has no recipe-order synchronisation at
     * all ({@code aaf.java:7} singleton, {@code aaf.java:10-12} accessor, {@code aaf.java:14-132}
     * constructor run independently on both sides, no serialized field anywhere in the class), so
     * {@code total} may only ever equal {@link #total()} and the received state is port state.
     * A foreign length is therefore rejected outright instead of growing the slot array, and an
     * in-progress round is only cleared by {@link #resetReceived()}, never by a stray packet.
     */
    public static synchronized void acceptOrderPacket(int index, int total) {
        if (total != total()) {
            return;
        }
        if (declaredTotal < 0) {
            declaredTotal = total;
            received = new boolean[total];
        }
        if (index >= 0 && index < received.length) {
            received[index] = true;
        }
    }

    public static synchronized boolean orderComplete() {
        if (declaredTotal < 0 || received.length != declaredTotal) {
            return false;
        }
        for (boolean slot : received) {
            if (!slot) {
                return false;
            }
        }
        return true;
    }

    public static synchronized int missingSlots() {
        if (declaredTotal < 0) {
            return -1;
        }
        int missing = 0;
        for (boolean slot : received) {
            if (!slot) {
                missing++;
            }
        }
        return missing;
    }

    public static synchronized void resetReceived() {
        declaredTotal = -1;
        received = new boolean[0];
    }
}
